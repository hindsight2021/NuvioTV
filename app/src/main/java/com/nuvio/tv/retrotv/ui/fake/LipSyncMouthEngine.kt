package com.nuvio.tv.retrotv.ui.fake

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Immutable per-frame mouth-blend and articulation kinematics produced by [LipSyncMouthEngine].
 */
data class LipSyncMouthFrame(
    val speakBlend: Float,
    val articulationSpeed: Float,
    val pauseSpeakingVideo: Boolean,
    val isSilencePause: Boolean,
    val vocalEnergy: Float,
    val emphasisNodPx: Float,
    val choreo: Char
)

/**
 * Sampled 20 FPS viseme & choreography envelope at a given audio playback timestamp.
 */
data class SampledViseme(
    val energy: Float,
    val consecutiveZeroCount: Int,
    val localTransitionRate: Float,
    val choreo: Char
)

/**
 * Frame-locked speech-to-mouth physics engine for Nuvio+ RetroTV studio hosts.
 *
 * Blends each host's locked-tripod 3D LivePortrait idle performance (closed lips, blinking,
 * natural breathing) with their 3D LivePortrait speaking performance (articulating jaw & lips),
 * driven by the real 20 FPS [lipSyncFrames] and [lipSyncChoreo] tracks synced to MediaPlayer ms:
 *
 * - Closes the mouth naturally on every intro jingle, breath, comma, and sentence pause (`'0'` / `'B'`).
 * - Opens crisply on syllable onset (45 ms fast attack) and closes smoothly on release (115 ms).
 * - Modulates speaking video playback speed (0.78x–1.26x) to match local syllable cadence & vowel energy.
 * - Applies a +35 ms acoustic lead compensation so lip opening lands right on vocal onset.
 * - Pauses the speaking video during extended silences (> 380 ms) so lips never drift or flap over silence.
 */
class LipSyncMouthEngine {

    private var currentSpeakBlend: Float = 0f
    private var currentArticulationSpeed: Float = 0.88f
    private var currentEmphasisNodPx: Float = 0f
    private var rhythmClockSec: Float = 0f

    fun step(
        isActivelySpeaking: Boolean,
        lipSyncFrames: String,
        lipSyncFps: Int,
        lipSyncChoreo: String,
        audioPositionMs: Long?,
        animTimeSec: Float,
        dtSec: Float
    ): LipSyncMouthFrame {
        val dt = dtSec.coerceIn(0f, 0.25f)

        var targetSpeakBlend = 0f
        var targetArticulationSpeed = 0.86f
        var pauseSpeakingVideo = true
        var isSilencePause = true
        var vocalEnergy = 0f
        var targetEmphasisNodPx = 0f
        var choreo = 'N'

        if (!isActivelySpeaking) {
            targetSpeakBlend = 0f
            targetArticulationSpeed = 0.86f
            pauseSpeakingVideo = true
            isSilencePause = true
        } else if (lipSyncFrames.isNotEmpty() && audioPositionMs != null && audioPositionMs >= 0L) {
            val sampled = sampleEnvelope(
                lipSyncFrames = lipSyncFrames,
                lipSyncFps = lipSyncFps,
                lipSyncChoreo = lipSyncChoreo,
                audioPositionMs = audioPositionMs + ACOUSTIC_LEAD_MS
            )
            vocalEnergy = sampled.energy
            choreo = sampled.choreo

            val silenceByZeros = sampled.consecutiveZeroCount >= 2
            val silenceByChoreo = sampled.choreo == 'B' && sampled.energy == 0f

            if (silenceByZeros || silenceByChoreo) {
                isSilencePause = true
                targetSpeakBlend = 0f
                targetArticulationSpeed = 0.72f
                pauseSpeakingVideo = sampled.consecutiveZeroCount >= 8
            } else {
                isSilencePause = false
                // Soft consonants ('1') blend slightly subtler than open vowels ('2'/'3'/'4')
                targetSpeakBlend = (0.58f + sampled.energy * 0.42f).coerceIn(0f, 1f)
                targetArticulationSpeed =
                    (0.82f + sampled.energy * 0.24f + sampled.localTransitionRate * 0.18f)
                        .coerceIn(0.78f, 1.26f)
                pauseSpeakingVideo = false
            }

            targetEmphasisNodPx = if (sampled.choreo == 'E' && !isSilencePause) {
                (sampled.energy * 1.8f).coerceIn(0f, 1.8f)
            } else {
                0f
            }
        } else {
            // Natural phrase-and-breath rhythm fallback when no frame envelope is supplied
            rhythmClockSec += dt
            val cycleSec = PHRASE_ACTIVE_SEC + PHRASE_BREATH_SEC
            val cyclePos = rhythmClockSec % cycleSec
            val inBreath = cyclePos >= PHRASE_ACTIVE_SEC

            if (inBreath) {
                isSilencePause = true
                targetSpeakBlend = 0f
                targetArticulationSpeed = 0.74f
                pauseSpeakingVideo = true
                vocalEnergy = 0f
                choreo = 'B'
            } else {
                val phase = cyclePos / PHRASE_ACTIVE_SEC
                val modulation = 0.5f + 0.5f * sin(phase * TWO_PI * 2.2f)
                val energy = (0.52f + 0.40f * modulation).coerceIn(0f, 1f)
                isSilencePause = false
                vocalEnergy = energy
                targetSpeakBlend = (0.58f + energy * 0.42f).coerceIn(0f, 1f)
                targetArticulationSpeed = (0.84f + energy * 0.24f).coerceIn(0.78f, 1.22f)
                pauseSpeakingVideo = false
                choreo = 'N'
            }
        }

        currentSpeakBlend = smoothAsymmetric(currentSpeakBlend, targetSpeakBlend, dt)
        currentArticulationSpeed = smoothSymmetric(currentArticulationSpeed, targetArticulationSpeed, dt, SPEED_SMOOTH_TAU_SEC)
        currentEmphasisNodPx = smoothSymmetric(currentEmphasisNodPx, targetEmphasisNodPx, dt, NOD_SMOOTH_TAU_SEC)

        val nodWithBreath = if (currentEmphasisNodPx > 0.05f) {
            val breath = 0.12f * sin(animTimeSec * TWO_PI * 0.35f)
            (currentEmphasisNodPx + breath).coerceIn(0f, 1.8f)
        } else {
            0f
        }

        return LipSyncMouthFrame(
            speakBlend = currentSpeakBlend.coerceIn(0f, 1f),
            articulationSpeed = currentArticulationSpeed.coerceIn(0.78f, 1.26f),
            pauseSpeakingVideo = pauseSpeakingVideo,
            isSilencePause = isSilencePause,
            vocalEnergy = vocalEnergy.coerceIn(0f, 1f),
            emphasisNodPx = nodWithBreath,
            choreo = choreo
        )
    }

    fun reset() {
        currentSpeakBlend = 0f
        currentArticulationSpeed = 0.88f
        currentEmphasisNodPx = 0f
        rhythmClockSec = 0f
    }

    private fun smoothAsymmetric(current: Float, target: Float, dtSec: Float): Float {
        val tauSec = if (target > current) ATTACK_TAU_SEC else RELEASE_TAU_SEC
        return smoothSymmetric(current, target, dtSec, tauSec)
    }

    private fun smoothSymmetric(current: Float, target: Float, dtSec: Float, tauSec: Float): Float {
        if (tauSec <= 0f || dtSec <= 0f) return current
        val alpha = 1f - exp(-dtSec / tauSec)
        return current + (target - current) * alpha
    }

    companion object {
        private const val ACOUSTIC_LEAD_MS = 35L
        private const val ATTACK_TAU_SEC = 0.045f
        private const val RELEASE_TAU_SEC = 0.115f
        private const val SPEED_SMOOTH_TAU_SEC = 0.085f
        private const val NOD_SMOOTH_TAU_SEC = 0.120f
        private const val PHRASE_ACTIVE_SEC = 2.55f
        private const val PHRASE_BREATH_SEC = 0.44f
        private const val TRANSITION_WINDOW = 4
        private const val TWO_PI = 6.2831855f

        fun sampleEnvelope(
            lipSyncFrames: String,
            lipSyncFps: Int,
            lipSyncChoreo: String,
            audioPositionMs: Long?
        ): SampledViseme {
            if (lipSyncFrames.isEmpty() || lipSyncFps <= 0 || audioPositionMs == null) {
                return SampledViseme(0f, 0, 0f, 'N')
            }

            val fps = lipSyncFps.coerceIn(5, 30)
            val frameIndex = ((audioPositionMs.coerceAtLeast(0L) * fps) / 1000L)
                .toInt()
                .coerceIn(0, lipSyncFrames.length - 1)

            val energy = energyForDigit(lipSyncFrames[frameIndex])
            val consecutiveZeroCount = countConsecutiveZeros(lipSyncFrames, frameIndex)
            val localTransitionRate = computeLocalTransitionRate(lipSyncFrames, frameIndex)
            val choreo = if (lipSyncChoreo.isNotEmpty()) {
                lipSyncChoreo[frameIndex.coerceIn(0, lipSyncChoreo.length - 1)]
            } else {
                'N'
            }

            return SampledViseme(
                energy = energy,
                consecutiveZeroCount = consecutiveZeroCount,
                localTransitionRate = localTransitionRate,
                choreo = choreo
            )
        }

        private fun energyForDigit(digit: Char): Float = when (digit) {
            '0' -> 0f
            '1' -> 0.50f
            '2' -> 1.0f
            '3' -> 0.82f
            '4' -> 0.90f
            else -> 0f
        }

        private fun countConsecutiveZeros(frames: String, index: Int): Int {
            if (frames[index] != '0') return 0
            var count = 1
            var left = index - 1
            while (left >= 0 && frames[left] == '0') {
                count++
                left--
            }
            var right = index + 1
            while (right < frames.length && frames[right] == '0') {
                count++
                right++
            }
            return count
        }

        private fun computeLocalTransitionRate(frames: String, index: Int): Float {
            val start = max(0, index - TRANSITION_WINDOW)
            val end = min(frames.length - 1, index + TRANSITION_WINDOW)
            if (end <= start) return 0f
            var transitions = 0
            var comparisons = 0
            for (i in start until end) {
                comparisons++
                if (frames[i] != frames[i + 1]) transitions++
            }
            return if (comparisons == 0) 0f else (transitions.toFloat() / comparisons.toFloat()).coerceIn(0f, 1f)
        }
    }
}
