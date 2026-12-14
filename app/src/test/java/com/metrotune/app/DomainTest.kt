package com.metrotune.app

import com.metrotune.app.domain.AccentLevel
import com.metrotune.app.domain.Instruments
import com.metrotune.app.domain.MetronomeConfig
import com.metrotune.app.domain.PitchDetector
import com.metrotune.app.domain.PitchMath
import com.metrotune.app.domain.TapTempo
import com.metrotune.app.domain.TempoMarking
import com.metrotune.app.domain.decodeAccents
import com.metrotune.app.domain.encode
import com.metrotune.app.domain.resizeAccents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sin

class DomainTest {

    private val accents = listOf(AccentLevel.NONE, AccentLevel.HIGH, AccentLevel.NORMAL, AccentLevel.NONE)

    @Test fun resizePreservesExistingAccentsWhenGrowing() {
        val grown = resizeAccents(accents, 6)
        assertEquals(accents, grown.take(4))
        assertTrue(grown.drop(4).all { it == AccentLevel.NORMAL })
    }

    @Test fun resizePreservesExistingAccentsWhenShrinking() {
        assertEquals(accents.take(2), resizeAccents(accents, 2))
    }

    @Test fun resizeClampsToLimits() {
        assertEquals(16, resizeAccents(accents, 99).size)
        assertEquals(1, resizeAccents(accents, 0).size)
    }

    @Test fun accentCyclesNoneNormalHigh() {
        assertEquals(AccentLevel.NORMAL, AccentLevel.NONE.next())
        assertEquals(AccentLevel.HIGH, AccentLevel.NORMAL.next())
        assertEquals(AccentLevel.NONE, AccentLevel.HIGH.next())
    }

    @Test fun accentsRoundTripThroughEncoding() {
        assertEquals(accents, decodeAccents(accents.encode()))
        assertEquals(4, decodeAccents("garbage").size)
    }

    @Test fun configClampsBpmAndValidatesNoteValue() {
        val cfg = MetronomeConfig().withBpm(9999).withBeats(7).withNoteValue(8).withNoteValue(5)
        assertEquals(500, cfg.bpm)
        assertEquals("7/8", cfg.signatureLabel)
    }

    @Test fun tapTempoAveragesIntervalsAndResetsAfterPause() {
        val tap = TapTempo()
        assertNull(tap.tap(0))
        assertEquals(120, tap.tap(500))
        assertEquals(120, tap.tap(1000))
        assertNull(tap.tap(10_000))
    }

    @Test fun italianTempoMarkingCapitalizesFirstLetter() {
        assertEquals("Prestissimo", TempoMarking.forBpm(200))
    }

    @Test fun concertA4IsInTune() {
        val reading = PitchMath.analyse(440.0)
        assertEquals("A4", reading.label)
        assertTrue(reading.isInTune)
    }

    @Test fun clarinetInBbTransposesUpAMajorSecond() {
        val reading = PitchMath.analyse(233.08, 440.0, Instruments.byId("bb_clarinet").semitones)
        assertEquals("C4", reading.label)
        assertEquals("A♯3", reading.concertLabel)
    }

    @Test fun altoSaxTransposesUpAMajorSixth() {
        assertEquals("C4", PitchMath.analyse(155.56, 440.0, Instruments.byId("alto_sax").semitones).label)
    }

    @Test fun instrumentsAreGroupedByKeyWithoutDroppingChoices() {
        assertEquals(listOf("C", "B♭", "A", "E♭", "F"), Instruments.byKey.map { it.key })
        assertEquals(
            Instruments.all.map { it.id }.toSet(),
            Instruments.byKey.flatMap { it.instruments }.map { it.id }.toSet(),
        )
        assertEquals(
            listOf("Clarinet", "Bass clarinet", "Trumpet / Cornet", "Soprano sax", "Tenor sax"),
            Instruments.byKey.single { it.key == "B♭" }.instruments.map { it.label },
        )
    }

    @Test fun yinFindsFrequencyWithinThreeCents() {
        val sampleRate = 44100
        val detector = PitchDetector(sampleRate)
        for (frequency in listOf(82.41, 110.0, 261.63, 440.0, 880.0, 1760.0)) {
            val samples = FloatArray(4096) { (0.4 * sin(2 * PI * frequency * it / sampleRate)).toFloat() }
            val result = detector.detect(samples)
            assertNotNull("no pitch for $frequency", result)
            val cents = 1200 * ln(result!!.frequencyHz / frequency) / ln(2.0)
            assertTrue("$frequency Hz off by $cents cents", abs(cents) < 3.0)
        }
    }

    @Test fun yinRejectsSilence() {
        assertNull(PitchDetector(44100).detect(FloatArray(4096)))
    }

}
