package com.metrotune.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.metrotune.app.R
import com.metrotune.app.ui.metronome.MetronomeEvent
import com.metrotune.app.ui.metronome.MetronomeScreen
import com.metrotune.app.ui.metronome.MetronomeViewModel
import com.metrotune.app.ui.presets.PresetsScreen
import com.metrotune.app.ui.tuner.TunerScreen
import com.metrotune.app.ui.tuner.TunerViewModel

private enum class Tab(val labelRes: Int, val icon: ImageVector) {
    Metronome(R.string.tab_metronome, Icons.Rounded.Speed),
    Presets(R.string.tab_presets, Icons.Rounded.Bookmarks),
    Tuner(R.string.tab_tuner, Icons.Rounded.GraphicEq),
}

@Composable
fun MetroTuneRoot() {
    val metronomeVm: MetronomeViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val tunerVm: TunerViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val metronomeState by metronomeVm.uiState.collectAsStateWithLifecycle()

    var tabIndex by rememberSaveable { mutableIntStateOf(Tab.Metronome.ordinal) }
    val tab = Tab.entries[tabIndex]

    val snackbarHost = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(metronomeVm) {
        metronomeVm.events.collect { event ->
            when (event) {
                is MetronomeEvent.Saved -> snackbarHost.showSnackbar(context.getString(R.string.event_saved, event.name), duration = SnackbarDuration.Short)
                is MetronomeEvent.Loaded -> snackbarHost.showSnackbar(context.getString(R.string.event_loaded, event.name), duration = SnackbarDuration.Short)
                is MetronomeEvent.Renamed -> snackbarHost.showSnackbar(context.getString(R.string.event_renamed, event.name), duration = SnackbarDuration.Short)
                MetronomeEvent.NameTaken -> snackbarHost.showSnackbar(context.getString(R.string.event_name_taken), duration = SnackbarDuration.Short)
                MetronomeEvent.RestoreFailed -> snackbarHost.showSnackbar(context.getString(R.string.event_restore_failed), duration = SnackbarDuration.Short)
                is MetronomeEvent.Deleted -> {
                    val result = snackbarHost.showSnackbar(
                        message = context.getString(R.string.event_deleted, event.preset.name),
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) metronomeVm.restorePreset(event.preset)
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHost) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Tab.entries.forEach { entry ->
                    NavigationBarItem(
                        selected = entry == tab,
                        onClick = { tabIndex = entry.ordinal },
                        icon = { Icon(entry.icon, contentDescription = null) },
                        label = { Text(stringResource(entry.labelRes)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        val contentModifier = Modifier.padding(padding)
        when (tab) {
            Tab.Metronome -> MetronomeScreen(metronomeState, metronomeVm, contentModifier)
            Tab.Presets -> PresetsScreen(
                presets = metronomeState.presets,
                activePresetId = metronomeState.activePreset?.id,
                onLoad = { preset ->
                    metronomeVm.loadPreset(preset)
                    tabIndex = Tab.Metronome.ordinal // jump straight to the metronome, ready to play
                },
                onDelete = metronomeVm::deletePreset,
                onRename = metronomeVm::renamePreset,
                modifier = contentModifier,
            )
            Tab.Tuner -> TunerScreen(tunerVm, contentModifier)
        }
    }
}
