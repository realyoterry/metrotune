package com.metrotune.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.metrotune.app.audio.MetronomeEngine
import com.metrotune.app.audio.MetronomeService
import com.metrotune.app.audio.TunerEngine
import com.metrotune.app.data.AppDatabase
import com.metrotune.app.data.PresetRepository
import com.metrotune.app.data.SettingsStore

/** Hand-rolled dependency container: small enough that a DI framework would be overkill. */
class AppContainer(context: Context) {
    private val database = Room.databaseBuilder(context, AppDatabase::class.java, "metrotune.db").build()
    val presetRepository = PresetRepository(database.presetDao())
    val settingsStore = SettingsStore(context)
    val metronomeEngine = MetronomeEngine(context)
    val tunerEngine = TunerEngine()
}

class MetroTuneApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MetronomeService.createChannel(this)
    }
}
