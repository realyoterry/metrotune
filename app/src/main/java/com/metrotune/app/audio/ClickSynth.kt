package com.metrotune.app.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Renders bright, lightly reverberant click waveforms once so the audio thread only copies samples. */
object ClickSynth {
    private const val DURATION_SEC = 0.105
    private const val ATTACK_SEC = 0.0005
    private const val DECAY_SEC = 0.012
    private const val RELEASE_SAMPLES = 96
    private val reflectionDelaysSec = doubleArrayOf(0.026, 0.048, 0.071)
    private val reflectionGains = doubleArrayOf(0.18, 0.10, 0.055)

    fun render(frequencyHz: Float, sampleRate: Int, peak: Float): ShortArray {
        val length = (sampleRate * DURATION_SEC).toInt()
        val attack = (sampleRate * ATTACK_SEC).toInt().coerceAtLeast(1)
        val out = ShortArray(length)
        for (i in 0 until length) {
            val t = i.toDouble() / sampleRate
            var sample = toneAt(frequencyHz, t) * envelope(t, i, attack)
            for (reflection in reflectionDelaysSec.indices) {
                val age = t - reflectionDelaysSec[reflection]
                if (age >= 0.0) {
                    sample += reflectionGains[reflection] *
                        toneAt(frequencyHz, age) * envelope(age, (age * sampleRate).toInt(), attack)
                }
            }
            val tail = length - i
            val release = if (tail < RELEASE_SAMPLES) tail.toDouble() / RELEASE_SAMPLES else 1.0
            out[i] = (sample / (1.35 * (1.0 + reflectionGains.sum())) *
                release * peak * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun toneAt(frequencyHz: Float, timeSec: Double): Double {
        val phase = 2.0 * PI * frequencyHz * timeSec
        return sin(phase) + 0.35 * sin(2.0 * phase) + 0.20 * sin(3.0 * phase)
    }

    private fun envelope(timeSec: Double, sampleIndex: Int, attack: Int): Double {
        var value = exp(-timeSec / DECAY_SEC)
        if (sampleIndex < attack) value *= sampleIndex.toDouble() / attack
        return value
    }
}
