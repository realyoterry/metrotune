# MetroTune

A dark-themed Android app that combines a **sample-accurate metronome**, a **chromatic tuner with instrument transposition**, and a **named preset manager** in one place. Built with Kotlin, Jetpack Compose and Material 3.

> Package: `com.metrotune.app` · Min SDK 26 (Android 8.0) · Target/Compile SDK 35

---

## Features

### Metronome
- **Tempo 1–500 BPM** via slider, `−` / `+` buttons (press and hold to repeat and accelerate), direct numeric entry (tap the big number) and **Tap Tempo** (averages the last 6 taps, resets after a 2 s pause).
- **Time signature**: 1–16 beats per bar, note value 2 / 4 / 8 / 16.
- **Per-beat accent customiser**: tap a beat pad to cycle `NONE` (muted) → `NORMAL` (800 Hz) → `HIGH` (1200 Hz) → `NONE`. The pad fill shows the level at a glance.
- Changing the numerator **resizes the pattern and keeps the accents you already set**; new beats start as `NORMAL`.
- The **playing beat is highlighted in real time**, synced to the audio output position rather than to a UI timer.
- **Glitch-free playback**: clicks are rendered straight into a low-latency `AudioTrack` on a dedicated audio-priority thread. Tempo and accent edits apply live, without restarting the stream.
- Runs as a **foreground service** with a notification (Stop action) so it keeps ticking with the screen off.

### Presets
- **Save** from the metronome screen: enter a name (e.g. *Song Intro 7/8*); BPM, time signature and the exact accent list are stored in **Room**. Saving under an existing name (case-insensitive) replaces that preset, with a warning in the dialog.
- **Preset library** tab with name, BPM, a time-signature badge and a mini accent-pattern preview.
- **Tap to load**: restores BPM, time signature and accents immediately, jumps to the metronome, and stores the preset id in **DataStore** so it is **auto-loaded on the next launch**.
- **Swipe to delete** (with Undo) and **rename**. The metronome screen shows which preset is active and whether you have modified it since.

### Chromatic tuner
- Smooth `RECORD_AUDIO` permission flow with a clear fallback card (explanation → request → "Open app settings" when permanently denied).
- Real-time pitch detection (YIN): note name + octave, frequency in Hz, and an animated **cents gauge from −50 to +50** that turns **green within ±5 cents**.
- **Transposition** for B♭ / A / E♭ clarinet, bass clarinet, B♭ trumpet, soprano / alto / tenor / baritone sax, French horn, English horn, piccolo, or concert pitch. When transposing, the written note is shown large and the sounding (concert) note underneath.
- Adjustable **A4 reference (400–480 Hz)** and **♯ / ♭ spelling**; both persist in DataStore.
- The metronome is stopped when the tuner starts listening so its clicks are not detected as a note.

### Design
Dark-only Material 3 theme: blue-black surfaces, periwinkle primary, amber accent for accented beats and mint for "in tune". Edge-to-edge layout, spring-animated pads and needle, large touch targets, TalkBack descriptions on pads, gauge and controls.

---

## Tech stack

| Area | Choice |
|---|---|
| Language / UI | Kotlin 2.0, Jetpack Compose, Material 3 (BOM 2024.12.01) |
| Architecture | MVVM with unidirectional data flow (`StateFlow` + `SharedFlow` events) |
| Persistence | Room 2.6 (presets), Preferences DataStore (last preset, tuner settings) |
| Audio out | `AudioTrack`, `PERFORMANCE_MODE_LOW_LATENCY`, 16-bit mono PCM |
| Audio in | `AudioRecord` + a pure-Kotlin **YIN** pitch detector |
| Concurrency | Kotlin Coroutines / Flow |
| DI | Small hand-written `AppContainer` (no framework needed at this size) |
| Build | Gradle 8.9, AGP 8.7, KSP, version catalog (`gradle/libs.versions.toml`) |
| Tests | JUnit 4 (domain logic + pitch detector on the JVM) |
| CI | GitHub Actions (tests, lint, debug APK) |

---

## Build & run

**Requirements:** Android Studio (Ladybug or newer) or JDK 17 + the Android SDK with platform 35.

```bash
git clone https://github.com/realyoterry/MetroTune.git
cd MetroTune

# Debug APK  ->  app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleDebug

# Install on a connected device / running emulator
./gradlew installDebug

# Unit tests and lint
./gradlew testDebugUnitTest lintDebug
```

Or open the folder in Android Studio and press **Run**. If Studio reports a missing `local.properties`, it will create it with your SDK path automatically (that file is git-ignored).

> The tuner needs a microphone. The emulator can route your computer's mic (Extended controls → Microphone), but a real device gives the best results. For the lowest metronome latency use a physical device and wired or low-latency headphones.

---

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
│   └── SettingsStore.kt                         DataStore (last preset, tuner prefs)
└── ui/
    ├── theme/               Dark Material 3 colours, type, shapes
    ├── metronome/           MetronomeScreen, BeatPads, MetronomeViewModel
    ├── presets/             PresetsScreen (swipe-to-delete, rename)
    ├── tuner/               TunerScreen, TunerGauge, TunerViewModel
    ├── Components.kt        SectionCard, RepeatIconButton, SegmentedPills, name dialog
    └── MetroTuneRoot.kt     Scaffold, bottom navigation, snackbar events
```

Data flow: `UI → ViewModel (StateFlow<UiState>) → Engine / Repository`. Screens are stateless composables that receive state and callbacks; the ViewModels own the state, and the engines own the hardware.

### How the metronome stays accurate
Timer-based metronomes (`Handler.postDelayed`, `delay()`) drift and jitter because the scheduler is not real-time. MetroTune instead treats the **audio stream itself as the clock**:

1. A dedicated thread (`THREAD_PRIORITY_URGENT_AUDIO`) writes small chunks (one hardware burst) into an `AudioTrack`.
2. Beat positions are absolute **frame indices** (stored as a `Double` so tempo is exact, not rounded to whole samples). A click is mixed in at the exact frame where a beat falls.
3. Tempo changes re-anchor to the last beat, so they take effect on the very next beat; accent edits are read at every beat.
4. For the visual highlight, each beat's frame index is queued and published only when `AudioTrack.playbackHeadPosition` reaches it, keeping the UI in step with what you hear.
5. On Stop, the stream is `stop()`ed (letting the last click decay) rather than cut off, which avoids pops.

**Tempo semantics:** BPM is the click rate. The note value (2/4/8/16) is the notational denominator shown in the time signature and saved with presets; it does not rescale the click rate.

### How the tuner works
`TunerEngine` reads 44.1 kHz mono audio in 1024-sample hops into a sliding 4096-sample window and applies a noise gate. `PitchDetector` runs **YIN** (difference function → cumulative mean normalisation → absolute threshold → parabolic interpolation), searching 50 Hz–2.2 kHz. `TunerViewModel` smooths readings and holds the last note for 350 ms to stop the display flickering. `PitchMath` converts frequency to the nearest note and cents using the chosen A4, then applies the instrument's semitone offset (`written = concert + offset`, e.g. +2 for B♭ clarinet).

### Presets
`PresetEntity` stores `bpm`, `beatsPerBar`, `noteValue` and the accent list as comma-separated codes. Names are unique and case-insensitive. The last-used preset id lives in DataStore and is resolved on startup; if that preset has been deleted the pointer is cleared.

---

## Testing

`app/src/test/.../DomainTest.kt` covers accent resizing and cycling, preset (de)serialisation, config clamping, tap tempo, note/cents maths, clarinet/sax transposition, and YIN accuracy (within 3 cents from 82 Hz to 1.76 kHz, plus silence rejection).

```bash
./gradlew testDebugUnitTest
```

---

## Roadmap ideas
- Subdivisions (eighths / triplets / sixteenths) and polyrhythms
- Volume and click-sound selection, count-in, speed trainer
- Setlists (ordered presets) and import / export
- Tuner: strings mode with target notes, waveform / spectrum view
- Home-screen widget and quick-settings tile for start / stop

## License
[MIT](LICENSE)
