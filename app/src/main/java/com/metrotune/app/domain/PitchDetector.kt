package com.metrotune.app.domain

import kotlin.math.max
import kotlin.math.min

/**
 * Monophonic pitch detector based on the YIN algorithm (de Cheveigné & Kawahara, 2002).
 * Pure Kotlin so it can be unit-tested on the JVM. Not thread-safe: use one instance per thread.
 */
class PitchDetector(
    private val sampleRate: Int,
    private val minFrequencyHz: Float = 50f,
    private val maxFrequencyHz: Float = 2200f,
    private val threshold: Float = 0.15f,
    private val fallbackThreshold: Float = 0.30f,
    private val maxWindow: Int = 2048,
) {
    data class Result(val frequencyHz: Float, val confidence: Float)

    private var cmndf = FloatArray(0)

    /** Returns the fundamental frequency of [samples] or null when no clear pitch is present. */
    fun detect(samples: FloatArray): Result? {
        val size = samples.size
        val tauMax = min((sampleRate / minFrequencyHz).toInt(), size / 2)
        val tauMin = max(2, (sampleRate / maxFrequencyHz).toInt())
        val window = min(size - tauMax, maxWindow)
        if (window <= tauMax / 2 || tauMin >= tauMax - 1) return null

        if (cmndf.size < tauMax + 1) cmndf = FloatArray(tauMax + 1)
        val d = cmndf

        // Step 1+2: difference function and cumulative mean normalised difference.
        d[0] = 1f
        var runningSum = 0f
        for (tau in 1..tauMax) {
            var sum = 0f
            for (j in 0 until window) {
                val delta = samples[j] - samples[j + tau]
                sum += delta * delta
            }
            runningSum += sum
            d[tau] = if (runningSum > 0f) sum * tau / runningSum else 1f
        }

        // Step 3: first dip below the absolute threshold (then walk down to its local minimum).
        var tauEstimate = -1
        var tau = tauMin
        while (tau < tauMax) {
            if (d[tau] < threshold) {
                while (tau + 1 < tauMax && d[tau + 1] < d[tau]) tau++
                tauEstimate = tau
                break
            }
            tau++
        }

        // Fallback: accept the global minimum if it is still reasonably periodic.
        if (tauEstimate == -1) {
            var best = tauMin
            for (t in tauMin until tauMax) if (d[t] < d[best]) best = t
            if (d[best] >= fallbackThreshold) return null
            tauEstimate = best
        }

        // Step 4: parabolic interpolation for sub-sample accuracy.
        val refined = if (tauEstimate in 1 until tauMax) {
            val s0 = d[tauEstimate - 1]
            val s1 = d[tauEstimate]
            val s2 = d[tauEstimate + 1]
            val denominator = 2f * (2f * s1 - s2 - s0)
            if (denominator != 0f) tauEstimate + (s2 - s0) / denominator else tauEstimate.toFloat()
        } else {
            tauEstimate.toFloat()
        }
        if (refined <= 0f) return null
        return Result(sampleRate / refined, (1f - d[tauEstimate]).coerceIn(0f, 1f))
    }
}
