package com.metrotune.app.ui.tuner

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrotune.app.AppContainer
import com.metrotune.app.data.TunerSettings
import com.metrotune.app.domain.Instruments
import com.metrotune.app.domain.NoteReading
import com.metrotune.app.domain.PitchMath
import com.metrotune.app.domain.Transposition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ln

data class TunerUiState(
    val listening: Boolean = false,
    val reading: NoteReading? = null,
    val settings: TunerSettings = TunerSettings(),
    val instrument: Transposition = Instruments.concert,
    val micError: Boolean = false,
    val permissionRequested: Boolean = false,
)

class TunerViewModel(private val container: AppContainer) : ViewModel() {

    private val engine = container.tunerEngine
    private val store = container.settingsStore

    private val frequency = MutableStateFlow<Double?>(null)
    private val listening = MutableStateFlow(false)
    private val micError = MutableStateFlow(false)
    private val permissionRequested = MutableStateFlow(false)
    private val pitchSamples = ArrayDeque<Double>()
    private var smoothedFrequency: Double? = null
    private var job: Job? = null

    val uiState: StateFlow<TunerUiState> = combine(
        frequency, store.tuner, listening, micError, permissionRequested,
    ) { hz, settings, isListening, error, requested ->
        val instrument = Instruments.byId(settings.instrumentId)
        TunerUiState(
            listening = isListening,
            reading = hz?.let { PitchMath.analyse(it, settings.a4Hz.toDouble(), instrument.semitones, settings.useFlats) },
            settings = settings,
            instrument = instrument,
            micError = error,
            permissionRequested = requested,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TunerUiState())

    fun markPermissionRequested() {
        permissionRequested.value = true
    }

    /** Starts listening. The caller must hold RECORD_AUDIO. */
    fun start() {
        if (job?.isActive == true) return
        // The metronome's clicks would otherwise be picked up as a pitch.
        container.metronomeEngine.stop()
        clearSmoothing()
        micError.value = false
        job = viewModelScope.launch {
            listening.value = true
            var lastVoicedAt = 0L
            try {
                engine.pitches().collect { pitch ->
                    val now = SystemClock.elapsedRealtime()
                    if (pitch == null) {
                        // Hold the last reading briefly so the display doesn't flicker between notes.
                        if (now - lastVoicedAt > HOLD_MS) {
                            clearSmoothing()
                            frequency.value = null
                        }
                    } else if (pitch.confidence >= MIN_CONFIDENCE) {
                        val f = pitch.frequencyHz.toDouble()
                        val next = stableFrequency(f)
                        lastVoicedAt = now
                        frequency.value = next
                    } else if (now - lastVoicedAt > HOLD_MS) {
                        clearSmoothing()
                        frequency.value = null
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                micError.value = true
            } finally {
                listening.value = false
                frequency.value = null
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        clearSmoothing()
        frequency.value = null
    }

    fun selectInstrument(id: String) = update { it.copy(instrumentId = id) }
    fun nudgeA4(delta: Int) = update { it.copy(a4Hz = (it.a4Hz + delta).coerceIn(TunerSettings.MIN_A4, TunerSettings.MAX_A4)) }
    fun setUseFlats(useFlats: Boolean) = update { it.copy(useFlats = useFlats) }

    private fun update(transform: (TunerSettings) -> TunerSettings) {
        viewModelScope.launch { store.updateTuner(transform) }
    }

    private companion object {
        const val HOLD_MS = 500L
        const val MIN_CONFIDENCE = 0.55f
        const val SAMPLE_COUNT = 7
    }

    private fun stableFrequency(frequencyHz: Double): Double {
        var previous = smoothedFrequency
        if (previous != null) {
            val semitones = abs(12.0 * ln(frequencyHz / previous) / ln(2.0))
            if (semitones > 12.0) {
                clearSmoothing()
                previous = null
            }
        }

        pitchSamples.addLast(frequencyHz)
        while (pitchSamples.size > SAMPLE_COUNT) pitchSamples.removeFirst()
        val sorted = pitchSamples.sorted()
        val median = sorted[sorted.size / 2]
        val next = if (previous != null) previous * 0.35 + median * 0.65 else median
        smoothedFrequency = next
        return next
    }

    private fun clearSmoothing() {
        pitchSamples.clear()
        smoothedFrequency = null
    }
}
