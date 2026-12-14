package com.tunome.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.tunome.app.audio.MetronomeEngine
import com.tunome.app.audio.MetronomeService
import com.tunome.app.audio.TunerEngine
import com.tunome.app.data.AppDatabase
import com.tunome.app.data.PresetRepository
import com.tunome.app.data.SettingsStore

/** Hand-rolled dependency container: small enough that a DI framework would be overkill. */
class AppContainer(context: Context) {
    private val database = Room.databaseBuilder(context, AppDatabase::class.java, "tunome.db").build()
    val presetRepository = PresetRepository(database.presetDao())
    val settingsStore = SettingsStore(context)
    val metronomeEngine = MetronomeEngine(context)
    val tunerEngine = TunerEngine()
}

class TunomeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MetronomeService.createChannel(this)
    }
}
