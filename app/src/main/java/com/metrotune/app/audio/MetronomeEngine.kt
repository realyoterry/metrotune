package com.metrotune.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import com.metrotune.app.domain.AccentLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Sample-accurate metronome.
 *
 * Instead of scheduling clicks with timers (which jitter), a dedicated high-priority thread
 * renders the click train directly into a low-latency [AudioTrack]. Beat positions are tracked as
 * absolute frame indices, so tempo is exact regardless of scheduler load. Tempo and accent changes
 * are picked up on the fly without restarting the stream.
 */
class MetronomeEngine(context: Context) {

    private val appContext = context.applicationContext
    private val lock = Any()

    private class Run {
        @Volatile var active = true
        var restartAfterStop = false
    }

    private var currentRun: Run? = null

    @Volatile private var bpm = 120
    @Volatile private var accentCodes = intArrayOf(2, 1, 1, 1)
    @Volatile private var volumeGain = 1f

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    /** Index of the beat currently being heard, or -1 when stopped. */
    private val _currentBeat = MutableStateFlow(-1)
    val currentBeat: StateFlow<Int> = _currentBeat.asStateFlow()

    val currentBpm: Int get() = bpm

    fun updateConfig(bpm: Int, accents: List<AccentLevel>, volumeGain: Float = 1f) {
        this.bpm = bpm.coerceAtLeast(1)
        this.accentCodes = IntArray(accents.size) { accents[it].code }.takeIf { it.isNotEmpty() } ?: intArrayOf(2)
        this.volumeGain = volumeGain.coerceIn(0f, 2f)
    }

    fun start() {
        var runToLaunch: Run? = null
        synchronized(lock) {
            val run = currentRun
            if (run == null) {
                runToLaunch = Run().also {
                    currentRun = it
                    _isPlaying.value = true
                }
            } else if (!run.active) {
                run.restartAfterStop = true
                _isPlaying.value = true
            }
        }
        runToLaunch?.let(::launchRun)
    }

    fun stop() {
        synchronized(lock) {
            currentRun?.apply {
                active = false
                restartAfterStop = false
            }
            _isPlaying.value = false
            _currentBeat.value = -1
        }
    }

    fun toggle() = if (_isPlaying.value) stop() else start()

    private fun launchRun(run: Run) {
        Thread({ renderLoop(run) }, "MetronomeAudio").apply { isDaemon = true }.start()
        MetronomeService.start(appContext)
    }

    private fun renderLoop(run: Run) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)

        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val sampleRate = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48_000
        val burst = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 256
        val chunkFrames = burst.coerceIn(64, 1024)
        val minBytes = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferBytes = max(minBytes, chunkFrames * 4 * 2)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setBufferSizeInBytes(bufferBytes)
                .build()
        } catch (e: Exception) {
            finishRun(run)
            return
        }

        val normalClick = ClickSynth.render(AccentLevel.NORMAL.clickFrequencyHz!!, sampleRate, 0.80f)
        val highClick = ClickSynth.render(AccentLevel.HIGH.clickFrequencyHz!!, sampleRate, 0.95f)
        val buffer = ShortArray(chunkFrames)

        var framesWritten = 0L          // frames handed to the track so far (absolute timeline)
        var nextBeatFrame = 0.0         // absolute frame of the next beat (fractional for exact tempo)
        var lastBeatFrame = 0.0
        var lastBpm = bpm
        var beatIndex = 0
        var click: ShortArray? = null
        var clickPos = 0
        val pendingFrames = ArrayDeque<Long>()
        val pendingBeats = ArrayDeque<Int>()

        try {
            track.play()
            while (run.active) {
                val bpmNow = bpm
                val gainNow = volumeGain
                val interval = sampleRate * 60.0 / bpmNow
                if (bpmNow != lastBpm) {
                    // Re-anchor on the last beat so tempo changes take effect on the very next beat.
                    nextBeatFrame = max(lastBeatFrame + interval, framesWritten.toDouble())
                    lastBpm = bpmNow
                }
                val codes = accentCodes

                for (i in 0 until chunkFrames) {
                    val frame = framesWritten + i
                    if (frame >= nextBeatFrame) {
                        if (beatIndex >= codes.size) beatIndex = 0
                        click = when (codes[beatIndex]) {
                            AccentLevel.HIGH.code -> highClick
                            AccentLevel.NORMAL.code -> normalClick
                            else -> null
                        }
                        clickPos = 0
                        pendingFrames.addLast(frame)
                        pendingBeats.addLast(beatIndex)
                        beatIndex++
                        lastBeatFrame = nextBeatFrame
                        nextBeatFrame += interval
                    }
                    var sample = 0
                    val current = click
                    if (current != null) {
                        sample = current[clickPos++].toInt()
                        if (clickPos >= current.size) click = null
                    }
                    buffer[i] = applyVolume(sample, gainNow)
                }

                val written = track.write(buffer, 0, chunkFrames)
                if (written <= 0) break
                framesWritten += written

                // Publish the beat once it has actually reached the output, not when it was queued.
                if (pendingFrames.isNotEmpty()) {
                    val head = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                    while (pendingFrames.isNotEmpty() && pendingFrames.first() <= head) {
                        pendingFrames.removeFirst()
                        val beat = pendingBeats.removeFirst()
                        if (run.active) _currentBeat.value = beat
                    }
                }
            }
        } catch (e: Exception) {
            // Fall through to cleanup; the UI is reset below.
        } finally {
            try {
                // stop() lets already-queued audio finish, so the last click decays naturally.
                track.stop()
                Thread.sleep(((bufferBytes / 2) * 1000L / sampleRate).coerceIn(10L, 120L))
            } catch (_: Exception) {
            }
            track.release()
            finishRun(run)
        }
    }

    private fun applyVolume(sample: Int, gain: Float): Short {
        val normalized = sample / Short.MAX_VALUE.toFloat()
        val adjusted = if (gain <= 1f) {
            normalized * gain
        } else {
            // Soft-limit boosts to avoid hard clipping in the PCM output.
            normalized * gain / (1f + (gain - 1f) * abs(normalized))
        }
        return (adjusted * Short.MAX_VALUE).roundToInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            .toShort()
    }

    /** A queued restart starts only after the previous run has released its AudioTrack. */
    private fun finishRun(run: Run) {
        var nextRun: Run? = null
        synchronized(lock) {
            if (currentRun === run) {
                if (run.restartAfterStop) {
                    nextRun = Run()
                    currentRun = nextRun
                    _isPlaying.value = true
                } else {
                    currentRun = null
                    _isPlaying.value = false
                    _currentBeat.value = -1
                }
            }
        }
        nextRun?.let(::launchRun)
    }
}
