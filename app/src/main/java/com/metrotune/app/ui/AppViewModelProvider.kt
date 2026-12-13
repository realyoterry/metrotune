package com.metrotune.app.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.metrotune.app.MetroTuneApp
import com.metrotune.app.ui.metronome.MetronomeViewModel
import com.metrotune.app.ui.tuner.TunerViewModel

object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { MetronomeViewModel(metroTuneApp().container) }
        initializer { TunerViewModel(metroTuneApp().container) }
    }
}

private fun CreationExtras.metroTuneApp(): MetroTuneApp =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MetroTuneApp
