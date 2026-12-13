package com.metrotune.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class TunerSettings(
    val a4Hz: Int = 440,
    val instrumentId: String = "concert",
    val useFlats: Boolean = false,
) {
    companion object {
        const val MIN_A4 = 400
        const val MAX_A4 = 480
    }
}

data class MetronomeSettings(
    val volumePercent: Int = DEFAULT_VOLUME_PERCENT,
) {
    companion object {
        const val MIN_VOLUME_PERCENT = 0
        const val DEFAULT_VOLUME_PERCENT = 100
        const val MAX_VOLUME_PERCENT = 200
    }
}

class SettingsStore(context: Context) {
    private val store = context.applicationContext.dataStore

    private val data: Flow<Preferences> = store.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    /** Id of the preset that was loaded or saved most recently; auto-loaded on the next launch. */
    val lastPresetId: Flow<Long?> = data.map { it[LAST_PRESET_ID] }.distinctUntilChanged()

    val metronomeVolume: Flow<Int> = data.map { prefs ->
        (prefs[METRONOME_VOLUME] ?: MetronomeSettings.DEFAULT_VOLUME_PERCENT)
            .coerceIn(MetronomeSettings.MIN_VOLUME_PERCENT, MetronomeSettings.MAX_VOLUME_PERCENT)
    }.distinctUntilChanged()

    suspend fun setLastPresetId(id: Long?) {
        store.edit { prefs -> if (id == null) prefs.remove(LAST_PRESET_ID) else prefs[LAST_PRESET_ID] = id }
    }

    suspend fun setMetronomeVolume(volumePercent: Int) {
        store.edit { prefs ->
            prefs[METRONOME_VOLUME] = volumePercent.coerceIn(
                MetronomeSettings.MIN_VOLUME_PERCENT,
                MetronomeSettings.MAX_VOLUME_PERCENT,
            )
        }
    }

    val tuner: Flow<TunerSettings> = data.map { prefs ->
        TunerSettings(
            a4Hz = (prefs[TUNER_A4] ?: 440).coerceIn(TunerSettings.MIN_A4, TunerSettings.MAX_A4),
            instrumentId = prefs[TUNER_INSTRUMENT] ?: "concert",
            useFlats = prefs[TUNER_FLATS] ?: false,
        )
    }.distinctUntilChanged()

    suspend fun updateTuner(transform: (TunerSettings) -> TunerSettings) {
        store.edit { prefs ->
            val current = TunerSettings(
                a4Hz = prefs[TUNER_A4] ?: 440,
                instrumentId = prefs[TUNER_INSTRUMENT] ?: "concert",
                useFlats = prefs[TUNER_FLATS] ?: false,
            )
            val next = transform(current)
            prefs[TUNER_A4] = next.a4Hz.coerceIn(TunerSettings.MIN_A4, TunerSettings.MAX_A4)
            prefs[TUNER_INSTRUMENT] = next.instrumentId
            prefs[TUNER_FLATS] = next.useFlats
        }
    }

    private companion object {
        val LAST_PRESET_ID = longPreferencesKey("last_preset_id")
        val METRONOME_VOLUME = intPreferencesKey("metronome_volume_percent")
        val TUNER_A4 = intPreferencesKey("tuner_a4_hz")
        val TUNER_INSTRUMENT = stringPreferencesKey("tuner_instrument")
        val TUNER_FLATS = booleanPreferencesKey("tuner_use_flats")
    }
}
