package com.metrotune.app.ui.metronome

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrotune.app.data.MetronomeSettings
import com.metrotune.app.AppContainer
import com.metrotune.app.domain.MetronomeConfig
import com.metrotune.app.domain.Preset
import com.metrotune.app.domain.TapTempo
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MetronomeUiState(
    val config: MetronomeConfig = MetronomeConfig(),
    val volumePercent: Int = MetronomeSettings.DEFAULT_VOLUME_PERCENT,
    val isPlaying: Boolean = false,
    val currentBeat: Int = -1,
    val presets: List<Preset> = emptyList(),
    val activePreset: Preset? = null,
) {
    /** True when the live settings differ from the preset they were loaded from. */
    val isModified: Boolean get() = activePreset != null && activePreset.config != config
}

sealed interface MetronomeEvent {
    data class Saved(val name: String) : MetronomeEvent
    data class Loaded(val name: String) : MetronomeEvent
    data class Renamed(val name: String) : MetronomeEvent
    data class Deleted(val preset: Preset) : MetronomeEvent
    data object NameTaken : MetronomeEvent
    data object RestoreFailed : MetronomeEvent
}

class MetronomeViewModel(container: AppContainer) : ViewModel() {

    private val engine = container.metronomeEngine
    private val repository = container.presetRepository
    private val settings = container.settingsStore
    private val tapTempo = TapTempo()

    private val config = MutableStateFlow(MetronomeConfig())
    private val volumePercent = MutableStateFlow(MetronomeSettings.DEFAULT_VOLUME_PERCENT)
    private val activePresetId = MutableStateFlow<Long?>(null)

    private val presets = repository.presets.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val playbackSettings = combine(config, volumePercent) { cfg, volume -> cfg to volume }

    val uiState: StateFlow<MetronomeUiState> = combine(
        playbackSettings, engine.isPlaying, engine.currentBeat, presets, activePresetId,
    ) { (cfg, volume), playing, beat, list, activeId ->
        MetronomeUiState(
            config = cfg,
            volumePercent = volume,
            isPlaying = playing,
            currentBeat = beat,
            presets = list,
            activePreset = list.firstOrNull { it.id == activeId },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MetronomeUiState())

    private val _events = MutableSharedFlow<MetronomeEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<MetronomeEvent> = _events.asSharedFlow()

    init {
        // Keep the audio engine in sync with settings, also while stopped so playback starts ready.
        viewModelScope.launch {
            playbackSettings.collect { (cfg, volume) ->
                engine.updateConfig(cfg.bpm, cfg.accents, volume / 100f)
            }
        }
        viewModelScope.launch {
            settings.metronomeVolume.collect { volumePercent.value = it }
        }
        // Auto-load the last-used preset.
        viewModelScope.launch {
            val lastId = settings.lastPresetId.first() ?: return@launch
            val preset = repository.get(lastId)
            if (preset != null) {
                config.value = preset.config
                activePresetId.value = preset.id
            } else {
                settings.setLastPresetId(null)
            }
        }
    }

    // --- Tempo -----------------------------------------------------------------------------

    fun setBpm(value: Int) = config.update { it.withBpm(value) }
    fun nudgeBpm(delta: Int) = config.update { it.withBpm(it.bpm + delta) }

    fun tap() {
        tapTempo.tap(SystemClock.elapsedRealtime())?.let(::setBpm)
    }

    // --- Time signature & accents ----------------------------------------------------------

    fun setBeatsPerBar(count: Int) = config.update { it.withBeats(count) }
    fun setNoteValue(value: Int) = config.update { it.withNoteValue(value) }
    fun cycleAccent(index: Int) = config.update { it.withAccentCycledAt(index) }
    fun setVolumePercent(value: Int) {
        val volume = value.coerceIn(
            MetronomeSettings.MIN_VOLUME_PERCENT,
            MetronomeSettings.MAX_VOLUME_PERCENT,
        )
        volumePercent.value = volume
        viewModelScope.launch { settings.setMetronomeVolume(volume) }
    }

    // --- Transport -------------------------------------------------------------------------

    fun togglePlay() = engine.toggle()
    fun stop() = engine.stop()

    // --- Presets ---------------------------------------------------------------------------

    fun savePreset(name: String) {
        viewModelScope.launch {
            val saved = repository.save(name, config.value)
            activePresetId.value = saved.id
            settings.setLastPresetId(saved.id)
            _events.emit(MetronomeEvent.Saved(saved.name))
        }
    }

    fun loadPreset(preset: Preset) {
        config.value = preset.config
        activePresetId.value = preset.id
        viewModelScope.launch {
            settings.setLastPresetId(preset.id)
            _events.emit(MetronomeEvent.Loaded(preset.name))
        }
    }

    fun renamePreset(preset: Preset, newName: String) {
        viewModelScope.launch {
            if (repository.rename(preset.id, newName)) {
                _events.emit(MetronomeEvent.Renamed(newName.trim()))
            } else {
                _events.emit(MetronomeEvent.NameTaken)
            }
        }
    }

    fun deletePreset(preset: Preset) {
        viewModelScope.launch {
            repository.delete(preset.id)
            if (activePresetId.value == preset.id) {
                activePresetId.value = null
                settings.setLastPresetId(null)
            }
            _events.emit(MetronomeEvent.Deleted(preset))
        }
    }

    fun restorePreset(preset: Preset) {
        viewModelScope.launch {
            if (repository.restore(preset)) {
                // Re-link if it was the one in use when deleted.
                if (config.value == preset.config && activePresetId.value == null) {
                    activePresetId.value = preset.id
                    settings.setLastPresetId(preset.id)
                }
            } else {
                _events.emit(MetronomeEvent.RestoreFailed)
            }
        }
    }

    override fun onCleared() {
        // Activity is finishing for good (not a rotation): don't leave the click running.
        engine.stop()
    }

    private inline fun MutableStateFlow<MetronomeConfig>.update(transform: (MetronomeConfig) -> MetronomeConfig) {
        value = transform(value)
    }
}
