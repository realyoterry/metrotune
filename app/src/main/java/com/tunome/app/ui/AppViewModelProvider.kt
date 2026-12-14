package com.tunome.app.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tunome.app.TunomeApp
import com.tunome.app.ui.metronome.MetronomeViewModel
import com.tunome.app.ui.tuner.TunerViewModel

object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { MetronomeViewModel(tunomeApp().container) }
        initializer { TunerViewModel(tunomeApp().container) }
    }
}

private fun CreationExtras.tunomeApp(): TunomeApp =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TunomeApp
