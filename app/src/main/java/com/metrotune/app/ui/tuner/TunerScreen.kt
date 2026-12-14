package com.metrotune.app.ui.tuner

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrotune.app.R
import com.metrotune.app.data.TunerSettings
import com.metrotune.app.domain.Instruments
import com.metrotune.app.domain.NoteReading
import com.metrotune.app.ui.RepeatIconButton
import com.metrotune.app.ui.SectionCard
import com.metrotune.app.ui.SegmentedPills
import com.metrotune.app.ui.theme.TextLow
import kotlin.math.roundToInt

@Composable
fun TunerScreen(vm: TunerViewModel, modifier: Modifier = Modifier) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current

    fun hasPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(hasPermission()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
        granted = result
        vm.markPermissionRequested()
    }

    // Ask once, automatically, the first time the tuner is opened.
    LaunchedEffect(Unit) {
        if (!granted && !state.permissionRequested) launcher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // Listen only while this screen is visible and in the foreground; re-check the permission on
    // every resume because the user may have toggled it in system settings.
    LifecycleResumeEffect(granted) {
        val nowGranted = hasPermission()
        if (nowGranted != granted) granted = nowGranted
        if (nowGranted) vm.start()
        onPauseOrDispose { vm.stop() }
    }

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val activity = context.findActivity()
    val permanentlyDenied = !granted && state.permissionRequested && activity != null &&
        !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.tuner_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = 8.dp),
        )

        when {
            !granted -> PermissionCard(
                blocked = permanentlyDenied,
                onGrant = { launcher.launch(Manifest.permission.RECORD_AUDIO) },
                onOpenSettings = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                },
            )
            state.micError -> ErrorCard(onRetry = vm::start)
            else -> ReadoutCard(state)
        }

        SettingsCard(
            settings = state.settings,
            instrumentId = state.instrument.id,
            onInstrument = vm::selectInstrument,
            onA4 = vm::nudgeA4,
            onFlats = vm::setUseFlats,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ReadoutCard(state: TunerUiState) {
    val reading = state.reading
    val color = centsColor(reading?.cents, TextLow)

    SectionCard {
        NoteDisplay(reading = reading, color = color)
        TunerGauge(cents = reading?.cents)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("♭", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = when {
                    reading == null -> stringResource(R.string.tuner_play_a_note)
                    reading.isInTune -> stringResource(R.string.tuner_in_tune)
                    else -> {
                        val cents = reading.cents.roundToInt()
                        val direction = stringResource(if (cents < 0) R.string.tuner_flat else R.string.tuner_sharp)
                        "${stringResource(R.string.tuner_cents, cents)}  $direction"
                    }
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (reading == null) MaterialTheme.colorScheme.onSurfaceVariant else color,
            )
            Text("♯", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NoteDisplay(reading: NoteReading?, color: Color) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (reading == null) {
            Text(
                text = "–",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 112.sp, lineHeight = 120.sp),
                color = TextLow,
            )
            Text(
                text = stringResource(R.string.tuner_listening),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = reading.noteName,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 112.sp, lineHeight = 120.sp),
                    color = color,
                )
                Text(
                    text = reading.octave.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = color.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 22.dp, start = 2.dp),
                )
            }
            Text(
                text = stringResource(R.string.tuner_hz, reading.frequencyHz),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (reading.label != reading.concertLabel) {
                Text(
                    text = stringResource(R.string.tuner_sounding, reading.concertLabel),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(blocked: Boolean, onGrant: () -> Unit, onOpenSettings: () -> Unit) {
    SectionCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MicOff, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(34.dp))
            }
            Text(stringResource(R.string.tuner_permission_title), style = MaterialTheme.typography.titleLarge)
            Text(
                text = stringResource(if (blocked) R.string.tuner_permission_blocked else R.string.tuner_permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = if (blocked) onOpenSettings else onGrant, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Rounded.Mic, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(if (blocked) R.string.tuner_permission_settings else R.string.tuner_permission_grant))
            }
        }
    }
}

@Composable
private fun ErrorCard(onRetry: () -> Unit) {
    SectionCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.MicOff, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(40.dp))
            Text(
                text = stringResource(R.string.tuner_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.tuner_retry)) }
        }
    }
}

@Composable
private fun SettingsCard(
    settings: TunerSettings,
    instrumentId: String,
    onInstrument: (String) -> Unit,
    onA4: (Int) -> Unit,
    onFlats: (Boolean) -> Unit,
) {
    SectionCard(title = stringResource(R.string.tuner_instrument)) {
        InstrumentPicker(selectedId = instrumentId, onSelect = onInstrument)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.tuner_a4), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(R.string.tuner_a4_value, settings.a4Hz),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RepeatIconButton(Icons.Rounded.Remove, "-1 Hz", onStep = { onA4(-1) }, size = 44.dp, enabled = settings.a4Hz > TunerSettings.MIN_A4)
            Spacer(Modifier.size(10.dp))
            RepeatIconButton(Icons.Rounded.Add, "+1 Hz", onStep = { onA4(1) }, size = 44.dp, enabled = settings.a4Hz < TunerSettings.MAX_A4)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.tuner_accidentals),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            SegmentedPills(
                options = listOf(false, true),
                selected = settings.useFlats,
                label = { if (it) "♭" else "♯" },
                onSelect = onFlats,
                modifier = Modifier.widthIn(min = 128.dp, max = 160.dp),
            )
        }
    }
}

@Composable
private fun InstrumentPicker(selectedId: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = Instruments.byId(selectedId)

    Box {
        Surface(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(selected.key, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = selected.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = selected.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Instruments.byKey.forEach { group ->
                Text(
                    text = group.key,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                )
                group.instruments.forEach { instrument ->
                    DropdownMenuItem(
                        text = {
                            Column(Modifier.widthIn(max = 280.dp)) {
                                Text(instrument.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    instrument.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        trailingIcon = {
                            if (instrument.id == selectedId) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        onClick = {
                            onSelect(instrument.id)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
