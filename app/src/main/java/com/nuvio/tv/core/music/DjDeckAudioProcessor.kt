package com.nuvio.tv.core.music

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan
import kotlin.math.tanh

/**
 * Real-time telemetry snapshot emitted by [DjDeckAudioProcessor] for Deck A / Deck B meters
 * and beat-reactive club lighting / laser choreography.
 */
data class DjMeterSnapshot(
    val vuLevel: Float = 0f,
    val peakHold: Float = 0f,
    val subBassEnergy: Float = 0f,
    val bassEnergy: Float = 0f,
    val midEnergy: Float = 0f,
    val highEnergy: Float = 0f,
    val snareTransient: Float = 0f,
    val hiHatShimmer: Float = 0f,
    val beatPulse: Float = 0f,
    val beatCount: Long = 0L,
    val estimatedBpm: Float = 0f,
    val liveWaveform: List<Float> = emptyList(),
    val spectrumBands: List<Float> = emptyList(),
)

/**
 * Unconditionally stable 12 dB/oct Cytomic (Andrew Simper) trapezoidal State Variable Filter.
 */
private class CytomicSvf {
    private var ic1eq: Float = 0f
    private var ic2eq: Float = 0f
    private var k: Float = 1.4142135f
    private var a1: Float = 0f
    private var a2: Float = 0f
    private var a3: Float = 0f

    var low: Float = 0f
        private set
    var band: Float = 0f
        private set
    var high: Float = 0f
        private set

    fun setParams(sampleRate: Float, cutoffHz: Float, q: Float = 0.70710677f) {
        val fc = cutoffHz.coerceIn(18f, sampleRate * 0.44f)
        val g = tan(PI * fc.toDouble() / sampleRate.toDouble()).toFloat()
        k = 1f / q.coerceAtLeast(0.5f)
        a1 = 1f / (1f + g * (g + k))
        a2 = g * a1
        a3 = g * a2
    }

    fun process(input: Float) {
        val v3 = input - ic2eq
        val v1 = a1 * ic1eq + a2 * v3
        val v2 = ic2eq + a2 * ic1eq + a3 * v3
        ic1eq = 2f * v1 - ic1eq
        ic2eq = 2f * v2 - ic2eq
        low = v2
        band = v1
        high = input - k * v1 - v2
    }

    fun reset() {
        ic1eq = 0f
        ic2eq = 0f
        low = 0f
        band = 0f
        high = 0f
    }
}

/**
 * Pro Media3 [BaseAudioProcessor] implementing per-deck:
 * - Complementary 12 dB/oct Cytomic SVF 3-band DJ Isolator (flat unity sum, true kill)
 * - Pioneer DJM-style resonant Sound Color FX filter (LPF `-1f` .. bypass `0f` .. HPF `+1f`)
 * - Beat-synced warm stereo Dub Echo / Delay tail for smooth filter-outs & BPM-jump drops
 * - Soft-knee master limiter
 * - Real-time multi-band audio-reactive telemetry (sub-bass, snare, hi-hat, kick onset, 16-band spectrum)
 */
@UnstableApi
class DjDeckAudioProcessor(
    val deckId: DjDeckId,
) : BaseAudioProcessor() {

    companion object {
        private const val MAX_CHANNELS = 8
        private const val LOW_CROSSOVER_HZ = 240f
        private const val HIGH_CROSSOVER_HZ = 2800f
        private const val WAVEFORM_SIZE = 32
        private const val SPECTRUM_BANDS = 16
        private const val GAIN_MIN = 0f
        private const val GAIN_MAX = 1.5f
        private const val MAX_ECHO_SEC = 1.2f
        private val BAND_CENTERS_HZ = floatArrayOf(
            55f, 110f, 220f, 440f, 880f, 1760f, 3600f, 7500f,
        )
    }

    @Volatile var lowGain: Float = 1.0f
    @Volatile var midGain: Float = 1.0f
    @Volatile var highGain: Float = 1.0f

    /** `-1f` = resonant LPF down to 180 Hz, `0f` = bypass, `+1f` = resonant HPF up to 4.8 kHz. */
    @Volatile var colorFilter: Float = 0.0f

    /** Beat-synced Dub Echo wet send (`0f..0.75f`). */
    @Volatile var echoMix: Float = 0.0f

    /** Delay time in milliseconds (typically 3/4 beat or 1/2 beat). */
    @Volatile var echoDelayMs: Float = 375f

    /** Echo feedback (`0f..0.78f`). */
    @Volatile var echoFeedback: Float = 0.54f

    private val meterLock = Any()
    private var vuLevel: Float = 0f
    private var peakHold: Float = 0f
    private var subBassEnergy: Float = 0f
    private var bassEnergy: Float = 0f
    private var midEnergy: Float = 0f
    private var highEnergy: Float = 0f
    private var snareTransient: Float = 0f
    private var hiHatShimmer: Float = 0f
    private var bassMovingAvg: Float = 0.045f
    private var snareMovingAvg: Float = 0.035f
    private var beatPulse: Float = 0f
    private var beatCount: Long = 0L
    private var processedFrames: Long = 0L
    private var lastKickFrame: Long = -1L
    private val kickIntervalsSec = FloatArray(16)
    private var kickIntervalWriteIdx = 0
    private var kickIntervalCount = 0
    private var estimatedBpm: Float = 0f
    private val waveformRing = FloatArray(WAVEFORM_SIZE)
    private var waveformWriteIdx = 0
    private val spectrumOut = FloatArray(SPECTRUM_BANDS)
    private var beatCooldownFrames = 0

    // Audio-thread DSP state
    private var configuredRate: Int = 44100
    private var configuredChannels: Int = 2

    private val isoLowSvf = Array(MAX_CHANNELS) { CytomicSvf() }
    private val isoHighSvf = Array(MAX_CHANNELS) { CytomicSvf() }
    private val colorSvf = Array(MAX_CHANNELS) { CytomicSvf() }
    private val echoHpSvf = Array(MAX_CHANNELS) { CytomicSvf() }

    private val meterSubSvf = CytomicSvf()
    private val meterSnareSvf = CytomicSvf()
    private val meterHiHatSvf = CytomicSvf()
    private val analyzerBank = Array(BAND_CENTERS_HZ.size) { CytomicSvf() }
    private val analyzerAccum = FloatArray(BAND_CENTERS_HZ.size)

    // Per-sample smoothed parameters (click-free sweeps)
    private var curLowGain = 1.0f
    private var curMidGain = 1.0f
    private var curHighGain = 1.0f
    private var curColorFilter = 0.0f
    private var lastColorCoeffVal = Float.NaN
    private var curEchoMix = 0.0f

    // Stereo / multi-channel Dub Echo ring buffer
    private var echoBuf: FloatArray = FloatArray(1)
    private var echoBufFrames: Int = 1
    private var echoWriteFrame: Int = 0
    private var echoTailEnergy: Float = 0f

    fun resetEq() {
        lowGain = 1.0f
        midGain = 1.0f
        highGain = 1.0f
        colorFilter = 0.0f
        echoMix = 0.0f
    }

    fun snapshot(): DjMeterSnapshot {
        synchronized(meterLock) {
            val wf = ArrayList<Float>(WAVEFORM_SIZE)
            for (i in 0 until WAVEFORM_SIZE) {
                wf.add(waveformRing[(waveformWriteIdx + i) % WAVEFORM_SIZE])
            }
            val spec = ArrayList<Float>(SPECTRUM_BANDS)
            for (i in 0 until SPECTRUM_BANDS) {
                spec.add(spectrumOut[i])
            }
            return DjMeterSnapshot(
                vuLevel = vuLevel,
                peakHold = peakHold,
                subBassEnergy = subBassEnergy,
                bassEnergy = bassEnergy,
                midEnergy = midEnergy,
                highEnergy = highEnergy,
                snareTransient = snareTransient,
                hiHatShimmer = hiHatShimmer,
                beatPulse = beatPulse,
                beatCount = beatCount,
                estimatedBpm = estimatedBpm,
                liveWaveform = wf,
                spectrumBands = spec,
            )
        }
    }

    override fun isActive(): Boolean = super.isActive()

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_FLOAT -> {
                configuredRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
                configuredChannels = inputAudioFormat.channelCount.coerceIn(1, MAX_CHANNELS)
                configureDsp()
                inputAudioFormat
            }
            else -> AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return

        val inputSize = inputBuffer.remaining()
        val format = inputAudioFormat
        val encoding = format.encoding
        val channels = format.channelCount.coerceIn(1, MAX_CHANNELS)
        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_FLOAT -> 4
            else -> {
                inputBuffer.position(inputBuffer.limit())
                return
            }
        }
        val frameBytes = channels * bytesPerSample
        val frameCount = inputSize / frameBytes
        if (frameCount <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }

        val src = inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val out = replaceOutputBuffer(frameCount * frameBytes).order(ByteOrder.LITTLE_ENDIAN)

        val targetLg = lowGain.coerceIn(GAIN_MIN, GAIN_MAX)
        val targetMg = midGain.coerceIn(GAIN_MIN, GAIN_MAX)
        val targetHg = highGain.coerceIn(GAIN_MIN, GAIN_MAX)
        val targetColor = colorFilter.coerceIn(-1f, 1f)
        val targetEcho = echoMix.coerceIn(0f, 0.75f)
        val fb = echoFeedback.coerceIn(0f, 0.78f)
        val delayFrames = ((configuredRate * echoDelayMs.coerceIn(80f, 1100f)) / 1000f)
            .roundToInt()
            .coerceIn(1, (echoBufFrames - 1).coerceAtLeast(1))
        val sr = configuredRate.toFloat()
        val smoothAlpha = (1f - exp(-1.0 / (sr * 0.008)).toFloat()).coerceIn(0.0005f, 0.05f)

        var peak = 0f
        var sumSub = 0f
        var sumBass = 0f
        var sumMid = 0f
        var sumHigh = 0f
        var sumSnare = 0f
        var sumHiHat = 0f
        analyzerAccum.fill(0f)

        val invCh = 1f / channels.toFloat()

        for (f in 0 until frameCount) {
            curLowGain += (targetLg - curLowGain) * smoothAlpha
            curMidGain += (targetMg - curMidGain) * smoothAlpha
            curHighGain += (targetHg - curHighGain) * smoothAlpha
            curColorFilter += (targetColor - curColorFilter) * smoothAlpha
            curEchoMix += (targetEcho - curEchoMix) * smoothAlpha

            if ((f and 31) == 0 && abs(curColorFilter - lastColorCoeffVal) > 0.004f) {
                updateColorFilterCoeffs(sr, curColorFilter)
                lastColorCoeffVal = curColorFilter
            }

            val colorActive = abs(curColorFilter) > 0.015f
            val colorDepth = abs(curColorFilter).coerceIn(0f, 1f)
            val colorWet = (colorDepth * 5f).coerceIn(0f, 1f)
            val echoActive = curEchoMix > 0.004f || echoTailEnergy > 0.0005f

            val readFrame = (echoWriteFrame - delayFrames + echoBufFrames) % echoBufFrames
            val readBase = readFrame * channels
            val writeBase = echoWriteFrame * channels

            var monoPost = 0f

            for (c in 0 until channels) {
                val x = if (encoding == C.ENCODING_PCM_16BIT) {
                    src.short.toFloat() / 32768f
                } else {
                    src.float
                }

                // Complementary 12 dB/oct 3-band DJ Isolator (low + mid + high == x when flat)
                isoLowSvf[c].process(x)
                val low = isoLowSvf[c].low
                val midHigh = x - low
                isoHighSvf[c].process(midHigh)
                val mid = isoHighSvf[c].low
                val high = midHigh - mid

                var sig = low * curLowGain + mid * curMidGain + high * curHighGain

                // Sound Color FX Resonant Filter (LPF < 0, HPF > 0)
                if (colorActive) {
                    colorSvf[c].process(sig)
                    val filtered = if (curColorFilter < 0f) colorSvf[c].low else colorSvf[c].high
                    sig = sig * (1f - colorWet) + filtered * colorWet
                }

                // Beat-synced warm Dub Echo
                if (echoActive && echoBuf.size >= echoBufFrames * channels) {
                    val delayed = echoBuf[readBase + c]
                    echoHpSvf[c].process(delayed)
                    val warmDelay = echoHpSvf[c].high
                    val feedIn = sig * curEchoMix + warmDelay * fb
                    echoBuf[writeBase + c] = if (abs(feedIn) > 0.85f) tanh(feedIn.toDouble()).toFloat() else feedIn
                    sig += warmDelay * (curEchoMix * 0.92f)
                    echoTailEnergy = echoTailEnergy * 0.9992f + abs(warmDelay) * 0.0008f
                }

                // Soft-knee club limiter
                val limited = if (abs(sig) > 0.90f) {
                    0.90f * (if (sig >= 0f) 1f else -1f) + 0.10f * tanh(((abs(sig) - 0.90f) * 6.0)).toFloat() * (if (sig >= 0f) 1f else -1f)
                } else {
                    sig
                }
                val clamped = limited.coerceIn(-1f, 1f)

                if (encoding == C.ENCODING_PCM_16BIT) {
                    val sample16 = (clamped * 32767f).roundToInt().coerceIn(-32768, 32767)
                    out.putShort(sample16.toShort())
                } else {
                    out.putFloat(clamped)
                }

                val amp = abs(clamped)
                if (amp > peak) peak = amp
                sumBass += abs(low * curLowGain)
                sumMid += abs(mid * curMidGain)
                sumHigh += abs(high * curHighGain)
                monoPost += clamped * invCh
            }

            if (echoActive) {
                echoWriteFrame = (echoWriteFrame + 1) % echoBufFrames
            }

            // Sub-bass, snare, hi-hat & 8-band spectrum analysis (decimated on every 2nd frame for low CPU)
            if ((f and 1) == 0) {
                meterSubSvf.process(monoPost)
                meterSnareSvf.process(monoPost)
                meterHiHatSvf.process(monoPost)
                sumSub += abs(meterSubSvf.low)
                sumSnare += abs(meterSnareSvf.band)
                sumHiHat += abs(meterHiHatSvf.high)
                for (b in analyzerBank.indices) {
                    analyzerBank[b].process(monoPost)
                    analyzerAccum[b] += abs(analyzerBank[b].band)
                }
            }
        }

        inputBuffer.position(inputBuffer.position() + frameCount * frameBytes)
        out.flip()

        val denom = (frameCount * channels).coerceAtLeast(1).toFloat()
        val halfFrames = ((frameCount + 1) / 2).coerceAtLeast(1).toFloat()
        updateMeters(
            peak = peak,
            sub = ((sumSub / halfFrames) * 2.2f).coerceIn(0f, 1f),
            bass = ((sumBass / denom) * 1.85f).coerceIn(0f, 1f),
            mid = ((sumMid / denom) * 1.95f).coerceIn(0f, 1f),
            high = ((sumHigh / denom) * 2.4f).coerceIn(0f, 1f),
            snare = ((sumSnare / halfFrames) * 2.8f).coerceIn(0f, 1f),
            hiHat = ((sumHiHat / halfFrames) * 3.2f).coerceIn(0f, 1f),
            halfFrames = halfFrames,
            frameCount = frameCount,
        )
    }

    override fun onFlush() {
        clearFilterStates()
        synchronized(meterLock) {
            processedFrames = 0L
            lastKickFrame = -1L
            kickIntervalWriteIdx = 0
            kickIntervalCount = 0
            estimatedBpm = 0f
            beatCooldownFrames = 0
        }
    }

    override fun onReset() {
        clearFilterStates()
        resetEq()
        synchronized(meterLock) {
            vuLevel = 0f
            peakHold = 0f
            subBassEnergy = 0f
            bassEnergy = 0f
            midEnergy = 0f
            highEnergy = 0f
            snareTransient = 0f
            hiHatShimmer = 0f
            bassMovingAvg = 0.045f
            snareMovingAvg = 0.035f
            beatPulse = 0f
            beatCount = 0L
            processedFrames = 0L
            lastKickFrame = -1L
            kickIntervalWriteIdx = 0
            kickIntervalCount = 0
            estimatedBpm = 0f
            beatCooldownFrames = 0
            waveformRing.fill(0f)
            waveformWriteIdx = 0
            spectrumOut.fill(0f)
        }
    }

    private fun configureDsp() {
        val sr = configuredRate.toFloat()
        val analysisSr = (sr * 0.5f).coerceAtLeast(4000f)
        for (c in 0 until MAX_CHANNELS) {
            isoLowSvf[c].setParams(sr, LOW_CROSSOVER_HZ, 0.7071f)
            isoHighSvf[c].setParams(sr, HIGH_CROSSOVER_HZ, 0.7071f)
            colorSvf[c].setParams(sr, 12_000f, 0.85f)
            echoHpSvf[c].setParams(sr, 260f, 0.7071f)
        }
        meterSubSvf.setParams(analysisSr, 110f, 0.75f)
        meterSnareSvf.setParams(analysisSr, 1900f, 1.15f)
        meterHiHatSvf.setParams(analysisSr, 6000f, 0.75f)
        for (b in analyzerBank.indices) {
            analyzerBank[b].setParams(analysisSr, BAND_CENTERS_HZ[b].coerceAtMost(analysisSr * 0.42f), 1.8f)
        }

        val maxFrames = (configuredRate * MAX_ECHO_SEC).roundToInt().coerceAtLeast(4096)
        echoBufFrames = maxFrames
        echoBuf = FloatArray(maxFrames * configuredChannels)
        echoWriteFrame = 0
        echoTailEnergy = 0f
        lastColorCoeffVal = Float.NaN
        clearFilterStates()
    }

    private fun updateColorFilterCoeffs(sr: Float, value: Float) {
        val depth = abs(value).coerceIn(0f, 1f)
        if (depth <= 0.015f) return
        val q = 0.85f + depth * 0.85f
        val cutoffHz = if (value < 0f) {
            // Exponential LPF sweep: 16 kHz -> 180 Hz
            16_000f * (180f / 16_000f).pow(depth)
        } else {
            // Exponential HPF sweep: 35 Hz -> 4.8 kHz
            35f * (4_800f / 35f).pow(depth)
        }
        for (c in 0 until configuredChannels) {
            colorSvf[c].setParams(sr, cutoffHz, q)
        }
    }

    private fun clearFilterStates() {
        for (c in 0 until MAX_CHANNELS) {
            isoLowSvf[c].reset()
            isoHighSvf[c].reset()
            colorSvf[c].reset()
            echoHpSvf[c].reset()
        }
        meterSubSvf.reset()
        meterSnareSvf.reset()
        meterHiHatSvf.reset()
        for (f in analyzerBank) f.reset()
        echoBuf.fill(0f)
        echoWriteFrame = 0
        echoTailEnergy = 0f
        curLowGain = lowGain
        curMidGain = midGain
        curHighGain = highGain
        curColorFilter = colorFilter
        curEchoMix = echoMix
        lastColorCoeffVal = Float.NaN
    }

    private fun updateMeters(
        peak: Float,
        sub: Float,
        bass: Float,
        mid: Float,
        high: Float,
        snare: Float,
        hiHat: Float,
        halfFrames: Float,
        frameCount: Int,
    ) {
        synchronized(meterLock) {
            vuLevel = (vuLevel * 0.58f + peak * 0.42f).coerceIn(0f, 1f)
            peakHold = if (vuLevel >= peakHold) vuLevel else (peakHold * 0.965f).coerceAtLeast(vuLevel)
            subBassEnergy = (subBassEnergy * 0.55f + sub * 0.45f).coerceIn(0f, 1f)
            bassEnergy = (bassEnergy * 0.60f + bass * 0.40f).coerceIn(0f, 1f)
            midEnergy = (midEnergy * 0.62f + mid * 0.38f).coerceIn(0f, 1f)
            highEnergy = (highEnergy * 0.62f + high * 0.38f).coerceIn(0f, 1f)
            hiHatShimmer = (hiHatShimmer * 0.58f + hiHat * 0.42f).coerceIn(0f, 1f)

            // Adaptive snare transient detector
            snareMovingAvg = snareMovingAvg * 0.92f + snare * 0.08f
            val snareSpike = if (snare > snareMovingAvg * 1.48f && snare > 0.08f) {
                ((snare - snareMovingAvg) * 3.2f).coerceIn(0.45f, 1f)
            } else {
                0f
            }
            snareTransient = if (snareSpike > snareTransient) snareSpike else (snareTransient * 0.74f).let { if (it < 0.02f) 0f else it }

            // Adaptive kick / bass onset detector + on-device median IOI BPM tracker
            processedFrames += frameCount.toLong()
            val kickMetric = sub * 0.62f + bass * 0.38f
            bassMovingAvg = bassMovingAvg * 0.93f + kickMetric * 0.07f
            beatCooldownFrames = (beatCooldownFrames - frameCount).coerceAtLeast(0)

            val transient = kickMetric > bassMovingAvg * 1.36f && kickMetric > 0.06f
            if (transient && beatCooldownFrames == 0) {
                beatPulse = 1f
                beatCount += 1L
                beatCooldownFrames = (configuredRate * 0.22f).roundToInt()

                if (lastKickFrame >= 0L && configuredRate > 0) {
                    val dtSec = (processedFrames - lastKickFrame).toFloat() / configuredRate.toFloat()
                    if (dtSec in 0.24f..1.50f) {
                        kickIntervalsSec[kickIntervalWriteIdx] = dtSec
                        kickIntervalWriteIdx = (kickIntervalWriteIdx + 1) % kickIntervalsSec.size
                        if (kickIntervalCount < kickIntervalsSec.size) kickIntervalCount++
                        if (kickIntervalCount >= 4) {
                            val sorted = FloatArray(kickIntervalCount) { i -> kickIntervalsSec[i] }
                            sorted.sort()
                            val medianSec = sorted[kickIntervalCount / 2]
                            var rawBpm = 60f / medianSec
                            while (rawBpm < 82f) rawBpm *= 2f
                            while (rawBpm > 172f) rawBpm *= 0.5f
                            estimatedBpm = if (estimatedBpm <= 0f) rawBpm else (estimatedBpm * 0.80f + rawBpm * 0.20f)
                        }
                    }
                }
                lastKickFrame = processedFrames
            } else {
                beatPulse = (beatPulse * 0.80f).let { if (it < 0.02f) 0f else it }
            }

            // Expand 8 resonant filterbank bands smoothly into 16 club spectrum bars
            val invHalf = 1f / halfFrames
            for (i in 0 until SPECTRUM_BANDS) {
                val pos = (i.toFloat() / (SPECTRUM_BANDS - 1)) * (analyzerAccum.size - 1)
                val lo = pos.toInt().coerceIn(0, analyzerAccum.lastIndex)
                val hi = (lo + 1).coerceIn(0, analyzerAccum.lastIndex)
                val frac = pos - lo
                val raw = (analyzerAccum[lo] * (1f - frac) + analyzerAccum[hi] * frac) * invHalf
                val boosted = (ln(1.0 + raw.toDouble() * 14.0) / ln(15.0)).toFloat().coerceIn(0f, 1f)
                spectrumOut[i] = (spectrumOut[i] * 0.52f + boosted * 0.48f).coerceIn(0f, 1f)
            }

            waveformRing[waveformWriteIdx] = (vuLevel * 0.78f + beatPulse * 0.22f).coerceIn(0.04f, 1f)
            waveformWriteIdx = (waveformWriteIdx + 1) % WAVEFORM_SIZE
        }
    }
}
