# MetroTune

A dark-themed Android app that combines a **sample-accurate metronome**, a **chromatic tuner with instrument transposition**, and a **named preset manager** in one place. Built with Kotlin, Jetpack Compose and Material 3.

> Package: `com.metrotune.app` · Min SDK 26 (Android 8.0) · Target/Compile SDK 35

---

## Features

### Metronome
- **Tempo 1–500 BPM** via slider, `−` / `+` buttons (press and hold to repeat and accelerate), direct numeric entry (tap the big number) and **Tap Tempo** (averages the last 6 taps, resets after a 2 s pause).
- **Time signature**: 1–16 beats per bar, note value 2 / 4 / 8 / 16.
- **Per-beat accent customiser**: tap a beat pad to cycle `NONE` (muted) → `NORMAL` (1000 Hz) → `HIGH` (1500 Hz) → `NONE`. The pad fill shows the level at a glance.
- Changing the numerator **resizes the pattern and keeps the accents you already set**; new beats start as `NORMAL`.
- **Beat indicators above the tempo readout** show each beat; the active beat animates in sync with the audio output position, not a UI timer. Accent pads stay visually steady during playback.
- **Adjustable volume** from muted to 200%, with boosted levels softly limited to reduce clipping. Volume applies live, is saved in DataStore, and is global rather than part of a preset.
- **Low-latency playback**: clicks are rendered into an `AudioTrack` on a dedicated audio-priority thread. Tempo, accent and volume edits apply live, without restarting the stream.
- Rapid stop/restart is serialized so a new audio track waits until the previous one is released.
- Runs as a **foreground service** with a notification (Stop action) so it keeps ticking with the screen off.

### Presets
- **Save** from the metronome screen: enter a name (e.g. *Song Intro 7/8*); BPM, time signature and the exact accent list are stored in **Room**. Saving under an existing name (case-insensitive) replaces that preset, with a warning in the dialog.
- **Preset library** tab with name, BPM, a time-signature badge and a mini accent-pattern preview.
- **Tap to load**: restores BPM, time signature and accents immediately, jumps to the metronome, and stores the preset id in **DataStore** so it is **auto-loaded on the next launch**.
- **Swipe to delete** (with Undo) and **rename**. The metronome screen shows which preset is active and whether you have modified it since.
- Volume is a separate app setting and is not stored in presets.

### Chromatic tuner
- Smooth `RECORD_AUDIO` permission flow with a clear fallback card (explanation → request → "Open app settings" when permanently denied).
- Real-time pitch detection (YIN): note name + octave, frequency in Hz, and an animated **cents gauge from −50 to +50** that turns **green within ±5 cents**. Confidence filtering and a seven-sample median help stabilize readings.
- **Transposition picker grouped by key**: C (concert pitch, piccolo), B♭ (clarinet, bass clarinet, trumpet / cornet, soprano and tenor sax), A (clarinet), E♭ (clarinet, alto and baritone sax), and F (French and English horn). When transposing, the written note is shown large and the sounding (concert) note underneath.
- Adjustable **A4 reference (400–480 Hz)** and **♯ / ♭ spelling**; both persist in DataStore.
- The metronome is stopped when the tuner starts listening so its clicks are not detected as a note. Microphone samples are analyzed on-device while listening and are not recorded or uploaded.

## Tech stack

| Area | Choice |
|---|---|
| Language / UI | Kotlin 2.0, Jetpack Compose, Material 3 (BOM 2024.12.01), bundled Lato font |
| Architecture | MVVM with unidirectional data flow (`StateFlow` + `SharedFlow` events) |
| Persistence | Room 2.6 (presets), Preferences DataStore (last preset, tuner settings and metronome volume) |
| Audio out | `AudioTrack`, `PERFORMANCE_MODE_LOW_LATENCY`, 16-bit mono PCM |
| Audio in | `AudioRecord` + a pure-Kotlin **YIN** pitch detector |
| Concurrency | Kotlin Coroutines / Flow |
| DI | Small hand-written `AppContainer` (no framework needed at this size) |
| Build | Gradle 8.9, AGP 8.7, KSP, version catalog (`gradle/libs.versions.toml`) |
| Tests | JUnit 4 (domain logic + pitch detector on the JVM) |
| CI | GitHub Actions (unit tests, lint and debug APK artifact on pushes to `main` and pull requests) |

## Direct downloads

Download the latest signed APK from [GitHub Releases](https://github.com/realyoterry/MetroTune/releases/latest). On your Android device, open the downloaded APK and follow the prompts to install it. Android may ask you to allow installs from your browser or file manager.

## Build & run

**Requirements:** Android Studio or JDK 17 + the Android SDK with platform 35.

```bash
git clone https://github.com/realyoterry/MetroTune.git
cd MetroTune
```

Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat installDebug
.\gradlew.bat testDebugUnitTest lintDebug
```

macOS / Linux:

```bash
./gradlew assembleDebug
./gradlew installDebug
./gradlew testDebugUnitTest lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

See [CONTRIBUTING.md](CONTRIBUTING.md) for development and validation steps and [SECURITY.md](SECURITY.md) for vulnerability reporting.

## Architecture

```
app/src/main/java/com/metrotune/app
├── MainActivity.kt          Edge-to-edge host for Compose
├── MetroTuneApp.kt          Application + AppContainer (manual DI)
├── domain/                  Pure Kotlin, no Android imports -> unit-testable
│   ├── MetronomeModels.kt   AccentLevel, MetronomeConfig, Preset, TapTempo, TempoMarking
│   ├── PitchMath.kt         Frequency -> note/cents, transposing instruments
│   └── PitchDetector.kt     YIN fundamental-frequency estimator
├── audio/
│   ├── MetronomeEngine.kt   Audio-thread click renderer + beat position tracking
│   ├── ClickSynth.kt        Pre-rendered, pop-free click waveforms
│   ├── MetronomeService.kt  Foreground service (notification + Stop)
│   └── TunerEngine.kt       AudioRecord -> Flow<Pitch?>
├── data/
│   ├── PresetEntity / PresetDao / AppDatabase   Room
│   ├── PresetRepository.kt                      save/rename/delete/restore
│   └── SettingsStore.kt                         DataStore (last preset, tuner prefs, volume)
└── ui/
    ├── theme/               Dark Material 3 colours, type, shapes
    ├── metronome/           MetronomeScreen, BeatPads, MetronomeViewModel
    ├── presets/             PresetsScreen (swipe-to-delete, rename)
    ├── tuner/               TunerScreen, TunerGauge, TunerViewModel
    ├── Components.kt        SectionCard, RepeatIconButton, SegmentedPills, name dialog
    └── MetroTuneRoot.kt     Scaffold, bottom navigation, snackbar events
```

Data flow: `UI → ViewModel (StateFlow<UiState>) → Engine / Repository`. Screens receive state and callbacks; ViewModels own application state, and engines own audio hardware.

### How the metronome stays accurate
Timer-based metronomes (`Handler.postDelayed`, `delay()`) drift and jitter because the scheduler is not real-time. MetroTune instead treats the **audio stream itself as the clock**:

1. A dedicated thread (`THREAD_PRIORITY_URGENT_AUDIO`) writes small chunks (one hardware burst) into an `AudioTrack`.
2. Beat positions are absolute **frame indices** (stored as a `Double` so tempo is exact, not rounded to whole samples). A click is mixed in at the exact frame where a beat falls.
3. Tempo changes re-anchor to the last beat, so they take effect on the very next beat; accent edits are read at every beat.
4. Each beat's frame index is queued and published only when `AudioTrack.playbackHeadPosition` reaches it, keeping the tempo-card indicator in step with what you hear.
5. On Stop, the old audio track is stopped and released before any queued restart launches, preventing overlapping metronome streams.

**Tempo semantics:** BPM is the click rate. The note value (2/4/8/16) is the notational denominator shown in the time signature and saved with presets; it does not rescale the click rate.

### How the tuner works
`TunerEngine` reads 44.1 kHz mono audio in 1024-sample hops into a sliding 4096-sample window and applies a noise gate. `PitchDetector` runs **YIN** (difference function → cumulative mean normalisation → absolute threshold → parabolic interpolation), searching 50 Hz–2.2 kHz. `TunerViewModel` filters low-confidence estimates, applies a seven-sample median and exponential smoothing, rejects octave jumps, and holds the last note for 500 ms to reduce display flicker. `PitchMath` converts frequency to the nearest note and cents using the chosen A4, then applies the instrument's semitone offset (`written = concert + offset`, e.g. +2 for B♭ clarinet).

### Presets
`PresetEntity` stores `bpm`, `beatsPerBar`, `noteValue` and the accent list as comma-separated codes. Names are unique and case-insensitive. The last-used preset id and metronome volume live in DataStore; the preset id is resolved on startup, and cleared if its preset has been deleted. Volume is global and is not included in presets.

## Testing

`app/src/test/.../DomainTest.kt` covers accent resizing and cycling, preset (de)serialisation, config clamping, tap tempo, note/cents maths, clarinet/sax transposition, and YIN accuracy (within 3 cents from 82 Hz to 1.76 kHz, plus silence rejection). `ClickSynthTest.kt` checks that the click waveform includes an audible reflection tail.

Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest
```

macOS / Linux:

```bash
./gradlew testDebugUnitTest
```

## Roadmap ideas
- Subdivisions (eighths / triplets / sixteenths) and polyrhythms
- Click-sound selection, count-in, speed trainer
- Setlists (ordered presets) and import / export
- Tuner: strings mode with target notes, waveform / spectrum view
- Home-screen widget and quick-settings tile for start / stop

## License
[MIT](LICENSE)
