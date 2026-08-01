# ClearVoice

Android app for cleaning voice recordings with on-device WebRTC audio effects.

## Features

- Record voice through the `VOICE_COMMUNICATION` path
- Import 16-bit PCM WAV files
- Clean with `NoiseSuppressor`, AEC, AGC plus a software high-pass + noise gate
- Save and share cleaned WAV output
- Self-test demo that runs without a microphone

Built with **Kotlin**, **Jetpack Compose**, and the Android `android.media.audiofx` WebRTC effects.

## Build

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Requires JDK 17 and Android SDK 34.
