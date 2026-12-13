package com.metrotune.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.metrotune.app.domain.PitchDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlin.math.sqrt

/** Streams detected pitches from the microphone. Cancelling collection releases the mic. */
class TunerEngine {

    data class Pitch(val frequencyHz: Float, val confidence: Float)

    /**
     * Emits a [Pitch] roughly every 23 ms, or null when the input is too quiet / not periodic.
     * Throws [IllegalStateException] if the microphone can't be opened.
     * Requires RECORD_AUDIO to be granted before collecting.
     */
    @SuppressLint("MissingPermission")
    fun pitches(): Flow<Pitch?> = flow {
        val sampleRate = SAMPLE_RATE
        val minBytes = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        check(minBytes > 0) { "Audio input unavailable" }

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC, sampleRate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBytes, HOP * 2 * 4),
            )
        } catch (e: SecurityException) {
            throw IllegalStateException("Microphone permission missing", e)
        }
        check(record.state == AudioRecord.STATE_INITIALIZED) {
            record.release()
            "Microphone could not be initialised"
        }

        val detector = PitchDetector(sampleRate)
        val window = FloatArray(WINDOW)
        val chunk = ShortArray(HOP)
        var filled = 0

        try {
            record.startRecording()
            while (currentCoroutineContext().isActive) {
                val read = record.read(chunk, 0, HOP)
                check(read > 0) { "Microphone read failed ($read)" }

                // Slide the analysis window forward by `read` samples.
                System.arraycopy(window, read, window, 0, WINDOW - read)
                val base = WINDOW - read
                for (i in 0 until read) window[base + i] = chunk[i] / 32768f
                filled = minOf(filled + read, WINDOW)
                if (filled < WINDOW) continue

                if (rms(window) < NOISE_GATE_RMS) {
                    emit(null)
                } else {
                    val result = detector.detect(window)
                    emit(result?.let { Pitch(it.frequencyHz, it.confidence) })
                }
            }
        } finally {
            try {
                record.stop()
            } catch (_: IllegalStateException) {
            }
            record.release()
        }
    }.flowOn(Dispatchers.IO)

    private fun rms(samples: FloatArray): Float {
        var sum = 0f
        for (s in samples) sum += s * s
        return sqrt(sum / samples.size)
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val WINDOW = 4096
        const val HOP = 1024
        const val NOISE_GATE_RMS = 0.006f
    }
}
