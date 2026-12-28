package com.nuvio.tv.core.music

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Result of harmonic & tempo matching between an outgoing and incoming DJ track.
 */
data class TempoMatchResult(
    val effectiveIncomingBpm: Float,
    val targetTempoRatio: Float,
    val bpmDiffRatio: Float,
    val transitionStyle: String,
    val beats: Int,
    val filterSweep: String,
    val bassSwap: Boolean,
    val bassSwapFraction: Float,
)

/**
 * Camelot Wheel harmonic compatibility, half/double-time aware tempo locking,
 * beat-quantized transition planning, and set ordering for the Pro AI DJ engine.
 */
object DjHarmonicPlanner {

    // Standard Camelot Wheel: 8A = Am / 8B = C, stepping clockwise by fifths.
    private val musicalKeyToCamelot: Map<String, Pair<Int, Char>> = buildMap {
        // Minor keys (A)
        put("abm", 1 to 'A'); put("g#m", 1 to 'A'); put("abmin", 1 to 'A'); put("g#min", 1 to 'A')
        put("ebm", 2 to 'A'); put("d#m", 2 to 'A'); put("ebmin", 2 to 'A'); put("d#min", 2 to 'A')
        put("bbm", 3 to 'A'); put("a#m", 3 to 'A'); put("bbmin", 3 to 'A'); put("a#min", 3 to 'A')
        put("fm", 4 to 'A'); put("fmin", 4 to 'A')
        put("cm", 5 to 'A'); put("cmin", 5 to 'A')
        put("gm", 6 to 'A'); put("gmin", 6 to 'A')
        put("dm", 7 to 'A'); put("dmin", 7 to 'A')
        put("am", 8 to 'A'); put("amin", 8 to 'A')
        put("em", 9 to 'A'); put("emin", 9 to 'A')
        put("bm", 10 to 'A'); put("bmin", 10 to 'A')
        put("f#m", 11 to 'A'); put("gbm", 11 to 'A'); put("f#min", 11 to 'A'); put("gbmin", 11 to 'A')
        put("c#m", 12 to 'A'); put("dbm", 12 to 'A'); put("c#min", 12 to 'A'); put("dbmin", 12 to 'A')
        // Major keys (B)
        put("b", 1 to 'B'); put("bmaj", 1 to 'B')
        put("f#", 2 to 'B'); put("gb", 2 to 'B'); put("f#maj", 2 to 'B'); put("gbmaj", 2 to 'B')
        put("db", 3 to 'B'); put("c#", 3 to 'B'); put("dbmaj", 3 to 'B'); put("c#maj", 3 to 'B')
        put("ab", 4 to 'B'); put("g#", 4 to 'B'); put("abmaj", 4 to 'B'); put("g#maj", 4 to 'B')
        put("eb", 5 to 'B'); put("d#", 5 to 'B'); put("ebmaj", 5 to 'B'); put("d#maj", 5 to 'B')
        put("bb", 6 to 'B'); put("a#", 6 to 'B'); put("bbmaj", 6 to 'B'); put("a#maj", 6 to 'B')
        put("f", 7 to 'B'); put("fmaj", 7 to 'B')
        put("c", 8 to 'B'); put("cmaj", 8 to 'B')
        put("g", 9 to 'B'); put("gmaj", 9 to 'B')
        put("d", 10 to 'B'); put("dmaj", 10 to 'B')
        put("a", 11 to 'B'); put("amaj", 11 to 'B')
        put("e", 12 to 'B'); put("emaj", 12 to 'B')
    }

    private val CAMELOT_REGEX = Regex("^(1[0-2]|[1-9])([ab])$")

    fun parseCamelot(key: String?): Pair<Int, Char>? {
        if (key.isNullOrBlank()) return null
        val normalized = key.trim().lowercase().replace(" ", "")
        CAMELOT_REGEX.matchEntire(normalized)?.let { m ->
            val num = m.groupValues[1].toIntOrNull() ?: return null
            val mode = m.groupValues[2].uppercase().first()
            return num to mode
        }
        musicalKeyToCamelot[normalized]?.let { return it }
        if (normalized.endsWith("major")) {
            musicalKeyToCamelot[normalized.removeSuffix("major")]?.let { return it }
        }
        if (normalized.endsWith("minor")) {
            musicalKeyToCamelot["${normalized.removeSuffix("minor")}m"]?.let { return it }
        }
        return null
    }

    /**
     * Camelot harmonic compatibility score in `0f..1f`.
     */
    fun harmonicCompatibility(keyA: String?, keyB: String?): Float {
        val a = parseCamelot(keyA) ?: return 0.55f
        val b = parseCamelot(keyB) ?: return 0.55f
        val (numA, modeA) = a
        val (numB, modeB) = b

        if (numA == numB && modeA == modeB) return 1.0f
        if (numA == numB && modeA != modeB) return 0.92f

        val rawDiff = abs(numA - numB)
        val dist = min(rawDiff, 12 - rawDiff)
        val forwardStep = (numB - numA + 12) % 12

        return when {
            dist == 1 && modeA == modeB -> 0.88f
            dist == 1 -> 0.78f
            dist == 2 && modeA == modeB -> 0.72f
            forwardStep == 7 && modeA == modeB -> 0.65f
            else -> (0.55f - (dist / 6f) * 0.40f).coerceIn(0.15f, 0.55f)
        }
    }

    /**
     * Half-time / double-time aware BPM matcher selecting the cleanest club transition style.
     */
    fun computeTempoMatch(
        outgoingBpm: Float,
        incomingBpm: Float,
        preferredStyle: DjMixStyle = DjMixStyle.AUTO,
    ): TempoMatchResult {
        val safeOut = outgoingBpm.takeIf { it in 55f..210f } ?: 122f
        val safeIn = incomingBpm.takeIf { it in 55f..210f } ?: 122f

        val multipliers = floatArrayOf(0.5f, 1.0f, 2.0f)
        var bestEffective = safeIn
        var bestDiff = Float.MAX_VALUE
        for (mult in multipliers) {
            val candidate = safeIn * mult
            val diff = abs(candidate - safeOut) / safeOut
            if (diff < bestDiff) {
                bestDiff = diff
                bestEffective = candidate
            }
        }

        val useEchoDrop = preferredStyle == DjMixStyle.ECHO_DROP ||
            (preferredStyle == DjMixStyle.AUTO && bestDiff > 0.12f)

        if (useEchoDrop) {
            return TempoMatchResult(
                effectiveIncomingBpm = bestEffective,
                targetTempoRatio = 1.0f,
                bpmDiffRatio = bestDiff,
                transitionStyle = "ECHO_DROP",
                beats = 8,
                filterSweep = "highpass",
                bassSwap = false,
                bassSwapFraction = 0.50f,
            )
        }

        val clampedRatio = (safeOut / bestEffective).coerceIn(0.92f, 1.08f)
        return if (bestDiff <= 0.06f || preferredStyle == DjMixStyle.CLUB_BLEND) {
            TempoMatchResult(
                effectiveIncomingBpm = bestEffective,
                targetTempoRatio = clampedRatio,
                bpmDiffRatio = bestDiff,
                transitionStyle = "HARMONIC_BLEND",
                beats = 32,
                filterSweep = "lowpass",
                bassSwap = true,
                bassSwapFraction = 0.50f,
            )
        } else {
            TempoMatchResult(
                effectiveIncomingBpm = bestEffective,
                targetTempoRatio = clampedRatio,
                bpmDiffRatio = bestDiff,
                transitionStyle = "TEMPO_RAMP",
                beats = 16,
                filterSweep = "lowpass",
                bassSwap = true,
                bassSwapFraction = 0.50f,
            )
        }
    }

    /**
     * Exact beat-aligned transition length in ms (quantized to musical bars).
     */
    fun beatAlignedFadeMs(
        bpm: Float,
        beats: Int,
        minMs: Long = 3_500L,
        maxMs: Long = 22_000L,
    ): Long {
        val safeBpm = bpm.takeIf { it in 55f..210f } ?: 122f
        val safeBeats = beats.coerceAtLeast(4)
        val rawMs = ((60_000.0 / safeBpm.toDouble()) * safeBeats).roundToInt().toLong()
        return rawMs.coerceIn(minMs, maxMs)
    }

    /**
     * Deterministically generates a musical intro -> drop -> breakdown -> outro contour waveform.
     */
    fun synthesizeContourWaveform(
        seed: String,
        energy: Float = 0.72f,
        bins: Int = 64,
    ): List<Float> {
        val safeBins = bins.coerceAtLeast(8)
        val safeEnergy = energy.coerceIn(0.25f, 1.0f)
        var state = ((seed.hashCode().toLong() and 0xFFFFFFFFL) or 1L)
        fun nextFloat(): Float {
            state = (state * 1664525L + 1013904223L) and 0xFFFFFFFFL
            return (state % 10_000L) / 10_000f
        }

        val out = ArrayList<Float>(safeBins)
        for (i in 0 until safeBins) {
            val t = i.toFloat() / (safeBins - 1).coerceAtLeast(1)
            val env = when {
                t < 0.12f -> lerp(0.24f, 0.58f, t / 0.12f)
                t < 0.24f -> lerp(0.58f, 0.92f, (t - 0.12f) / 0.12f)
                t < 0.52f -> 0.86f + (nextFloat() - 0.5f) * 0.18f
                t < 0.66f -> lerp(0.84f, 0.44f, (t - 0.52f) / 0.14f)
                t < 0.86f -> lerp(0.62f, 0.94f, (t - 0.66f) / 0.20f)
                else -> lerp(0.74f, 0.26f, (t - 0.86f) / 0.14f)
            }
            val barAccent = if (i % 4 == 0) 0.08f else 0f
            val jitter = (nextFloat() - 0.5f) * 0.14f
            out.add((env * (0.62f + safeEnergy * 0.42f) + barAccent + jitter).coerceIn(0.12f, 0.98f))
        }
        return out
    }

    /**
     * Builds a beat-quantized [EclipseDjTransitionPlan] for an outgoing -> incoming pair.
     */
    fun buildTransitionPlan(
        outgoing: EclipseTrack,
        incoming: EclipseTrack,
        preferredStyle: DjMixStyle = DjMixStyle.AUTO,
    ): EclipseDjTransitionPlan {
        val outBpm = outgoing.resolvedBpm()
        val inBpm = incoming.resolvedBpm()
        val tempo = computeTempoMatch(outBpm, inBpm, preferredStyle)
        val fadeMs = beatAlignedFadeMs(outBpm, tempo.beats)
        val compat = harmonicCompatibility(outgoing.resolvedKey(), incoming.resolvedKey())

        val outDurMs = (outgoing.durationSec.takeIf { it > 0 }?.times(1000L) ?: 210_000L)
        val preferredOutCue = outgoing.djMeta?.mixOutMs?.takeIf { it in 20_000L..(outDurMs - 6_000L).coerceAtLeast(20_000L) }
            ?: (outDurMs - fadeMs - 4_000L).coerceAtLeast(20_000L)
        val inCue = incoming.djMeta?.mixInMs?.takeIf { it in 0L..45_000L } ?: 8_000L

        val keyTag = when {
            compat >= 0.92f -> "Harmonic Lock (${outgoing.resolvedKey()}→${incoming.resolvedKey()})"
            compat >= 0.80f -> "Key Glide (${outgoing.resolvedKey()}→${incoming.resolvedKey()})"
            else -> "Key Shift (${outgoing.resolvedKey()}→${incoming.resolvedKey()})"
        }
        val styleTag = when (tempo.transitionStyle) {
            "ECHO_DROP" -> "Echo-Out Drop • ${tempo.beats}-Beat"
            "TEMPO_RAMP" -> "Tempo Ramp • ${outBpm.roundToInt()}→${inBpm.roundToInt()} BPM"
            else -> "${tempo.beats}-Beat Bass-Swap Blend"
        }

        return EclipseDjTransitionPlan(
            transitionStartMs = preferredOutCue,
            fadeMs = fadeMs,
            incomingCueMs = inCue,
            outgoingBpm = outBpm,
            incomingBpm = inBpm,
            targetTempoRatio = tempo.targetTempoRatio,
            bassSwap = tempo.bassSwap,
            bassSwapFraction = tempo.bassSwapFraction,
            filterSweep = tempo.filterSweep,
            transitionStyle = tempo.transitionStyle,
            djNote = "$styleTag • $keyTag",
        )
    }

    /**
     * Orders tracks harmonically when server plans are absent, and ensures every adjacent
     * pair has a beat-quantized [EclipseDjTransitionPlan] and non-empty contour waveform.
     */
    fun orderAndPlanSet(
        tracks: List<EclipseTrack>,
        preferredStyle: DjMixStyle = DjMixStyle.AUTO,
        preserveFirst: Boolean = true,
    ): List<EclipseTrack> {
        if (tracks.isEmpty()) return emptyList()

        val hasServerPlan = tracks.any { it.djMeta?.transitionPlan != null }
        val ordered = if (tracks.size <= 2 || hasServerPlan) {
            tracks
        } else {
            val remaining = tracks.toMutableList()
            val result = ArrayList<EclipseTrack>(tracks.size)
            val first = if (preserveFirst) remaining.removeAt(0) else remaining.removeAt(0)
            result.add(first)
            while (remaining.isNotEmpty()) {
                val cur = result.last()
                var bestIdx = 0
                var bestScore = Float.NEGATIVE_INFINITY
                for (i in remaining.indices) {
                    val cand = remaining[i]
                    val match = computeTempoMatch(cur.resolvedBpm(), cand.resolvedBpm(), preferredStyle)
                    val bpmScore = (1f - (match.bpmDiffRatio * 4f)).coerceIn(0f, 1f)
                    val keyScore = harmonicCompatibility(cur.resolvedKey(), cand.resolvedKey())
                    val score = bpmScore * 0.60f + keyScore * 0.40f
                    if (score > bestScore) {
                        bestScore = score
                        bestIdx = i
                    }
                }
                result.add(remaining.removeAt(bestIdx))
            }
            result
        }

        return ordered.mapIndexed { idx, track ->
            val existingMeta = track.djMeta ?: EclipseDjTrackMeta()
            val waveform = existingMeta.waveform.ifEmpty {
                synthesizeContourWaveform(
                    seed = "${track.id}|${track.title}|${track.artist}",
                    energy = existingMeta.energy,
                )
            }
            val next = ordered.getOrNull(idx + 1)
            val plan = when {
                next == null -> existingMeta.transitionPlan
                existingMeta.transitionPlan != null && preferredStyle == DjMixStyle.AUTO -> existingMeta.transitionPlan
                else -> buildTransitionPlan(track, next, preferredStyle)
            }
            track.copy(
                djMeta = existingMeta.copy(
                    waveform = waveform,
                    transitionPlan = plan,
                ),
            )
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)
}
