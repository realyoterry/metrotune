package com.metrotune.app.domain

import kotlin.math.roundToInt

object Limits {
    const val MIN_BPM = 1
    const val MAX_BPM = 500
    const val MIN_BEATS = 1
    const val MAX_BEATS = 16
    const val DEFAULT_BPM = 120
    val NOTE_VALUES = listOf(2, 4, 8, 16)
}

/** Loudness / pitch class of a single beat. Tapping a beat cycles NONE -> NORMAL -> HIGH -> NONE. */
enum class AccentLevel(val code: Int, val clickFrequencyHz: Float?) {
    NONE(0, null),
    NORMAL(1, 1000f),
    HIGH(2, 1500f);

    fun next(): AccentLevel = when (this) {
        NONE -> NORMAL
        NORMAL -> HIGH
        HIGH -> NONE
    }

    companion object {
        fun fromCode(code: Int): AccentLevel = entries.firstOrNull { it.code == code } ?: NORMAL
    }
}

fun defaultAccents(beats: Int): List<AccentLevel> =
    List(beats.coerceIn(Limits.MIN_BEATS, Limits.MAX_BEATS)) { if (it == 0) AccentLevel.HIGH else AccentLevel.NORMAL }

/**
 * Resizes an accent list. Existing accent states are preserved for every beat that still exists;
 * new beats start as NORMAL.
 */
fun resizeAccents(old: List<AccentLevel>, newSize: Int): List<AccentLevel> {
    val size = newSize.coerceIn(Limits.MIN_BEATS, Limits.MAX_BEATS)
    return List(size) { i -> old.getOrNull(i) ?: AccentLevel.NORMAL }
}

fun List<AccentLevel>.encode(): String = joinToString(",") { it.code.toString() }

fun decodeAccents(raw: String, fallbackBeats: Int = 4): List<AccentLevel> {
    val parsed = raw.split(',').mapNotNull { it.trim().toIntOrNull() }.map(AccentLevel::fromCode)
    return if (parsed.isEmpty()) defaultAccents(fallbackBeats) else parsed.take(Limits.MAX_BEATS)
}

/**
 * Complete state of the metronome. `beatsPerBar` is always `accents.size`, which keeps the
 * time-signature numerator and the accent pattern impossible to desynchronise.
 *
 * BPM is the click rate; [noteValue] is the notational denominator shown in the time signature.
 */
data class MetronomeConfig(
    val bpm: Int = Limits.DEFAULT_BPM,
    val noteValue: Int = 4,
    val accents: List<AccentLevel> = defaultAccents(4),
) {
    val beatsPerBar: Int get() = accents.size
    val signatureLabel: String get() = "$beatsPerBar/$noteValue"

    fun withBpm(value: Int) = copy(bpm = value.coerceIn(Limits.MIN_BPM, Limits.MAX_BPM))
    fun withBeats(count: Int) = copy(accents = resizeAccents(accents, count))
    fun withNoteValue(value: Int) = if (value in Limits.NOTE_VALUES) copy(noteValue = value) else this
    fun withAccentCycledAt(index: Int): MetronomeConfig {
        if (index !in accents.indices) return this
        return copy(accents = accents.toMutableList().also { it[index] = it[index].next() })
    }
}

data class Preset(
    val id: Long,
    val name: String,
    val config: MetronomeConfig,
    val updatedAt: Long,
)

/** Averages the last few taps; a pause longer than [resetAfterMs] starts a new measurement. */
class TapTempo(
    private val maxTaps: Int = 6,
    private val resetAfterMs: Long = 2000L,
) {
    private val taps = ArrayDeque<Long>()

    /** Registers a tap and returns the estimated BPM, or null until two taps are known. */
    fun tap(nowMs: Long): Int? {
        if (taps.isNotEmpty() && nowMs - taps.last() > resetAfterMs) taps.clear()
        taps.addLast(nowMs)
        while (taps.size > maxTaps) taps.removeFirst()
        if (taps.size < 2) return null
        val averageInterval = (taps.last() - taps.first()).toDouble() / (taps.size - 1)
        if (averageInterval <= 0.0) return null
        return (60_000.0 / averageInterval).roundToInt().coerceIn(Limits.MIN_BPM, Limits.MAX_BPM)
    }

    fun reset() = taps.clear()
}

/** Classical Italian tempo terms for the BPM read-out. */
object TempoMarking {
    fun forBpm(bpm: Int): String = when {
        bpm < 40 -> "Grave"
        bpm < 60 -> "Largo"
        bpm < 66 -> "Larghetto"
        bpm < 76 -> "Adagio"
        bpm < 108 -> "Andante"
        bpm < 120 -> "Moderato"
        bpm < 156 -> "Allegro"
        bpm < 176 -> "Vivace"
        bpm < 200 -> "Presto"
        else -> "Prestissimo"
    }
}
