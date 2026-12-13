# Contributing

Contributions to MetroTune are welcome. For bugs or feature ideas, open a GitHub issue first so the change can be discussed before implementation.

## Development setup

- Android Studio, or JDK 17 with Android SDK Platform 35 installed.
- A running emulator or Android device for audio and UI testing.

Clone the repository, open it in Android Studio, and allow Gradle sync to finish. From Windows PowerShell, run:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug
.\gradlew.bat assembleDebug
```

On macOS or Linux, use `./gradlew` with the same task names. Install the debug build on a connected device or emulator with `.\gradlew.bat installDebug` on Windows or `./gradlew installDebug` elsewhere.

## Changes and pull requests

- Keep changes focused and follow existing Kotlin, Compose, and MVVM patterns.
- Add or update focused tests for behavior changes. CI runs JVM unit tests, Android lint, and a debug APK build.
- Test audio-related changes on a real device when possible; emulator audio behavior may differ.
- For UI changes, include a screenshot or a concise description of the affected screen and interaction.
- Update the README when user-visible behavior or setup instructions change.
- Never include signing keys, passwords, `local.properties`, or generated build artifacts in a commit.
- Use a descriptive pull request title and explain the motivation, implementation, and validation performed.

The project is licensed under the [MIT License](LICENSE). By submitting a contribution, you agree that it may be distributed under that license.
