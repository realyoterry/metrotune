package com.metrotune.app.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Renders short, pop-free click waveforms once so the audio thread only copies samples. */
object ClickSynth {
    private const val DURATION_SEC = 0.040
    private const val ATTACK_SEC = 0.001
    private const val DECAY_SEC = 0.009
    private const val RELEASE_SAMPLES = 96

    fun render(frequencyHz: Float, sampleRate: Int, peak: Float): ShortArray {
        val length = (sampleRate * DURATION_SEC).toInt()
        val attack = (sampleRate * ATTACK_SEC).toInt().coerceAtLeast(1)
        val out = ShortArray(length)
        for (i in 0 until length) {
            val t = i.toDouble() / sampleRate
            val phase = 2.0 * PI * frequencyHz * t
            // Fundamental plus a touch of 2nd harmonic gives a woodblock-like, easy-to-hear tone.
            val tone = sin(phase) + 0.35 * sin(2.0 * phase)
            var envelope = exp(-t / DECAY_SEC)
            if (i < attack) envelope *= i.toDouble() / attack
            val tail = length - i
            if (tail < RELEASE_SAMPLES) envelope *= tail.toDouble() / RELEASE_SAMPLES
            out[i] = (tone / 1.35 * envelope * peak * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
