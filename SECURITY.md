# Security Policy

## Supported versions

Security fixes are intended for the latest release and the current default branch. Older releases may not receive fixes.

## Reporting a vulnerability

Please do not report security vulnerabilities in public issues or pull requests. Use GitHub's **Report a vulnerability** option on the repository's Security page to send a private report. Include the affected version, Android version/device where relevant, impact, and steps to reproduce. Avoid including real personal data, credentials, or private recordings in reports.

If the repository does not offer private vulnerability reporting, open a public issue asking maintainers for a private reporting channel, but do not include vulnerability details until one is available.

## App data

The tuner processes microphone samples on-device while listening and does not record or upload them. The application does not request Android's `INTERNET` permission. Presets and preferences are stored using Room and Preferences DataStore.
