package com.metrotune.app.ui.metronome

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.metrotune.app.R
import com.metrotune.app.domain.Limits
import com.metrotune.app.domain.TempoMarking
import com.metrotune.app.data.MetronomeSettings
import com.metrotune.app.ui.PresetNameDialog
import com.metrotune.app.ui.RepeatIconButton
import com.metrotune.app.ui.SectionCard
import com.metrotune.app.ui.SegmentedPills
import com.metrotune.app.ui.theme.Coral
import kotlin.math.roundToInt

@Composable
fun MetronomeScreen(
    state: MetronomeUiState,
    vm: MetronomeViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val config = state.config

    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var showBpmDialog by rememberSaveable { mutableStateOf(false) }
    var notificationPermissionAsked by rememberSaveable { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // Keep the screen awake while the click is running so the beat pads stay visible.
    DisposableEffect(state.isPlaying) {
        view.keepScreenOn = state.isPlaying
        onDispose { view.keepScreenOn = false }
    }

    fun onPlayStop() {
        // The foreground-service notification needs a runtime permission on Android 13+. Ask once;
        // playback works either way.
        if (!state.isPlaying && Build.VERSION.SDK_INT >= 33 && !notificationPermissionAsked &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionAsked = true
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.togglePlay()
    }

    Column(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(state = state, onSave = { showSaveDialog = true })
            TempoCard(
                bpm = config.bpm,
                beatCount = config.beatsPerBar,
                currentBeat = state.currentBeat,
                isPlaying = state.isPlaying,
                onBpmChange = vm::setBpm,
                onNudge = vm::nudgeBpm,
                onTap = vm::tap,
                onEdit = { showBpmDialog = true },
            )
            TimeSignatureCard(
                beats = config.beatsPerBar,
                noteValue = config.noteValue,
                onBeatsChange = vm::setBeatsPerBar,
                onNoteValueChange = vm::setNoteValue,
            )
            SectionCard(title = stringResource(R.string.accents_title)) {
                BeatPads(
                    accents = config.accents,
                    onCycle = vm::cycleAccent,
                )
            }
            VolumeCard(
                volumePercent = state.volumePercent,
                onVolumeChange = vm::setVolumePercent,
            )
            Spacer(Modifier.height(4.dp))
        }
        PlayButton(
            isPlaying = state.isPlaying,
            onClick = ::onPlayStop,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }

    if (showSaveDialog) {
        PresetNameDialog(
            title = stringResource(R.string.save_dialog_title),
            initialName = state.activePreset?.name.orEmpty(),
            confirmLabel = stringResource(R.string.action_save),
            summary = stringResource(R.string.preset_summary, config.bpm, config.signatureLabel),
            existingNames = state.presets.map { it.name.lowercase() }.toSet(),
            ownName = null,
            allowOverwrite = true,
            onConfirm = { name ->
                vm.savePreset(name)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false },
        )
    }

    if (showBpmDialog) {
        BpmDialog(
            initial = config.bpm,
            onConfirm = {
                vm.setBpm(it)
                showBpmDialog = false
            },
            onDismiss = { showBpmDialog = false },
        )
    }
}

@Composable
private fun Header(state: MetronomeUiState, onSave: () -> Unit) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.metronome_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(onClick = onSave) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_save))
            }
        }
        state.activePreset?.let { preset ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(
                            if (state.isModified) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                            CircleShape,
                        ),
                )
                Text(
                    text = if (state.isModified) "${preset.name} · ${stringResource(R.string.preset_modified)}" else preset.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TempoCard(
    bpm: Int,
    beatCount: Int,
    currentBeat: Int,
    isPlaying: Boolean,
    onBpmChange: (Int) -> Unit,
    onNudge: (Int) -> Unit,
    onTap: () -> Unit,
    onEdit: () -> Unit,
) {
    SectionCard {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BeatIndicators(
                beatCount = beatCount,
                currentBeat = currentBeat,
                isPlaying = isPlaying,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            Text(
                text = bpm.toString(),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clickable(onClickLabel = stringResource(R.string.bpm_dialog_title), onClick = onEdit)
                    .padding(horizontal = 16.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.bpm_unit),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "·",
                    color = MaterialTheme.colorScheme.outline,
                )
                Text(
                    text = TempoMarking.forBpm(bpm),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        val sliderDescription = stringResource(R.string.bpm_slider_desc)
        Slider(
            value = bpm.toFloat(),
            onValueChange = { onBpmChange(it.roundToInt()) },
            valueRange = Limits.MIN_BPM.toFloat()..Limits.MAX_BPM.toFloat(),
            modifier = Modifier.semantics { contentDescription = sliderDescription },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RepeatIconButton(Icons.Rounded.Remove, stringResource(R.string.bpm_decrease), onStep = { onNudge(-1) })
            OutlinedButton(
                onClick = onTap,
                modifier = Modifier.weight(1f).height(56.dp),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Icon(Icons.Rounded.TouchApp, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.tap_tempo), style = MaterialTheme.typography.labelLarge)
            }
            RepeatIconButton(Icons.Rounded.Add, stringResource(R.string.bpm_increase), onStep = { onNudge(1) })
        }
    }
}

@Composable
private fun TimeSignatureCard(
    beats: Int,
    noteValue: Int,
    onBeatsChange: (Int) -> Unit,
    onNoteValueChange: (Int) -> Unit,
) {
    SectionCard(title = stringResource(R.string.time_signature)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RepeatIconButton(
                Icons.Rounded.Remove, stringResource(R.string.beats_decrease),
                onStep = { onBeatsChange(beats - 1) }, size = 44.dp, enabled = beats > Limits.MIN_BEATS,
            )
            val beatsDescription = stringResource(R.string.beats_value_desc, beats)
            Text(
                text = beats.toString(),
                style = MaterialTheme.typography.displayMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.width(100.dp).semantics { contentDescription = beatsDescription },
            )
            RepeatIconButton(
                Icons.Rounded.Add, stringResource(R.string.beats_increase),
                onStep = { onBeatsChange(beats + 1) }, size = 44.dp, enabled = beats < Limits.MAX_BEATS,
            )
            Text(
                text = "/",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.outline,
            )
            Spacer(Modifier.weight(1f))
        }
        SegmentedPills(
            options = Limits.NOTE_VALUES,
            selected = noteValue,
            label = { it.toString() },
            onSelect = onNoteValueChange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun VolumeCard(volumePercent: Int, onVolumeChange: (Int) -> Unit) {
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.metronome_volume).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.metronome_volume_percent, volumePercent),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val description = stringResource(R.string.metronome_volume_desc)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.VolumeDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = volumePercent.toFloat(),
                onValueChange = { onVolumeChange(it.roundToInt()) },
                valueRange = MetronomeSettings.MIN_VOLUME_PERCENT.toFloat()..MetronomeSettings.MAX_VOLUME_PERCENT.toFloat(),
                modifier = Modifier.weight(1f).semantics { contentDescription = description },
            )
            Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlayButton(isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val container by animateColorAsState(
        if (isPlaying) Coral else MaterialTheme.colorScheme.primary,
        label = "playColor",
    )
    val content = if (isPlaying) Color(0xFF2B0000) else MaterialTheme.colorScheme.onPrimary
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(72.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(34.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(if (isPlaying) R.string.action_stop else R.string.action_play).uppercase(),
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
private fun BpmDialog(initial: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial.toString()) }
    val value = text.toIntOrNull()
    val valid = value != null && value in Limits.MIN_BPM..Limits.MAX_BPM
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.bpm_dialog_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(3) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                label = { Text(stringResource(R.string.bpm_dialog_label)) },
                isError = !valid,
                supportingText = { if (!valid) Text(stringResource(R.string.bpm_dialog_error)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value!!) }, enabled = valid) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
