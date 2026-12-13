package com.metrotune.app.domain

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * A transposing instrument. [semitones] is (written pitch - sounding pitch): a B♭ clarinet
 * sounds a major second below the written note, so its offset is +2.
 */
data class Transposition(
    val id: String,
    val label: String,
    val detail: String,
    val semitones: Int,
)

object Instruments {
    val concert = Transposition("concert", "Concert pitch (C)", "Flute, violin, piano, voice, guitar", 0)

    val all: List<Transposition> = listOf(
        concert,
        Transposition("bb_clarinet", "Clarinet in B♭", "Written C sounds B♭ (down a major 2nd)", 2),
        Transposition("a_clarinet", "Clarinet in A", "Written C sounds A (down a minor 3rd)", 3),
        Transposition("eb_clarinet", "Clarinet in E♭", "Written C sounds E♭ (up a minor 3rd)", -3),
        Transposition("bass_clarinet", "Bass clarinet in B♭", "Written C sounds B♭ an octave and a 2nd lower", 14),
        Transposition("bb_trumpet", "Trumpet / Cornet in B♭", "Written C sounds B♭", 2),
        Transposition("soprano_sax", "Soprano sax (B♭)", "Written C sounds B♭", 2),
        Transposition("alto_sax", "Alto sax (E♭)", "Written C sounds E♭ (down a major 6th)", 9),
        Transposition("tenor_sax", "Tenor sax (B♭)", "Written C sounds B♭ an octave and a 2nd lower", 14),
        Transposition("bari_sax", "Baritone sax (E♭)", "Written C sounds E♭ an octave and a 6th lower", 21),
        Transposition("f_horn", "French horn (F)", "Written C sounds F (down a perfect 5th)", 7),
        Transposition("english_horn", "English horn (F)", "Written C sounds F (down a perfect 5th)", 7),
        Transposition("piccolo", "Piccolo", "Sounds an octave above written", -12),
    )

    fun byId(id: String?): Transposition = all.firstOrNull { it.id == id } ?: concert
}

data class NoteReading(
    /** Note as it would be written for the selected instrument, e.g. "C♯". */
    val noteName: String,
    val octave: Int,
    /** Concert (sounding) pitch of the same note. */
    val concertNoteName: String,
    val concertOctave: Int,
    val frequencyHz: Double,
    /** Deviation from the nearest semitone, -50..+50. */
    val cents: Double,
) {
    val label: String get() = "$noteName$octave"
    val concertLabel: String get() = "$concertNoteName$concertOctave"
    val isInTune: Boolean get() = abs(cents) <= PitchMath.IN_TUNE_CENTS
}

object PitchMath {
    const val IN_TUNE_CENTS = 5.0

    private val SHARP_NAMES = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
    private val FLAT_NAMES = listOf("C", "D♭", "D", "E♭", "E", "F", "G♭", "G", "A♭", "A", "B♭", "B")

    fun midiFromFrequency(frequencyHz: Double, a4Hz: Double): Double =
        69.0 + 12.0 * ln(frequencyHz / a4Hz) / ln(2.0)

    fun noteName(midi: Int, useFlats: Boolean): String =
        (if (useFlats) FLAT_NAMES else SHARP_NAMES)[Math.floorMod(midi, 12)]

    fun octave(midi: Int): Int = Math.floorDiv(midi, 12) - 1

    fun analyse(
        frequencyHz: Double,
        a4Hz: Double = 440.0,
        transposeSemitones: Int = 0,
        useFlats: Boolean = false,
    ): NoteReading {
        val exactMidi = midiFromFrequency(frequencyHz, a4Hz)
        val nearest = exactMidi.roundToInt()
        val cents = (exactMidi - nearest) * 100.0
        val written = nearest + transposeSemitones
        return NoteReading(
            noteName = noteName(written, useFlats),
            octave = octave(written),
            concertNoteName = noteName(nearest, useFlats),
            concertOctave = octave(nearest),
            frequencyHz = frequencyHz,
            cents = cents,
        )
    }
}
