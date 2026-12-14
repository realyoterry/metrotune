package com.metrotune.app.audio

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class ClickSynthTest {

    @Test
    fun clickHasAudibleReflectionsAfterTheInitialTone() {
        val sampleRate = 48_000
        val samples = ClickSynth.render(1000f, sampleRate, 0.9f)

        assertTrue("click should include its reflection tail", samples.size > sampleRate / 12)
        assertTrue("late reflections should remain audible", rms(samples, sampleRate, 0.072, 0.092) > 250.0)
    }

    private fun rms(samples: ShortArray, sampleRate: Int, fromSec: Double, toSec: Double): Double {
        val start = (fromSec * sampleRate).toInt()
        val end = (toSec * sampleRate).toInt()
        val meanSquare = samples.sliceArray(start until end).map { it.toDouble() * it }.average()
        return sqrt(meanSquare)
    }
}
