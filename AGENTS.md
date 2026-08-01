# AGENTS.md

## Project

ClearVoice is a single-module Android app (Kotlin + Jetpack Compose) for cleaning
recorded voice using the platform WebRTC audio effects (NoiseSuppressor, AEC,
AGC) plus a small software cleanup pass. The Gradle module is `:app`.

- Core cleaning logic — `AudioCleaner`, `WavWriter`, `WavReader`, `DemoSignal` —
  is pure Kotlin and runs on the JVM, so it is unit-testable without a device.
- `VoiceRecorder` and `AudioEffectsController` use `AudioRecord` +
  `android.media.audiofx`, which require a real device/emulator to actually
  capture audio (they compile and are covered indirectly, but do not record
  under Robolectric).
- UI is Jetpack Compose (`ClearVoiceScreen` + Material3 theme).

## Cursor Cloud specific instructions

Toolchain is baked into the VM (installed during environment setup, not by the
update script) and env vars are exported from `~/.bashrc`:

- Build with **JDK 17** (`JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64`). The VM
  also has JDK 21 as the default `java`; do not build with it — Android Gradle
  Plugin 8.5 targets JDK 17 and using 21 can cause toolchain warnings/failures.
- `ANDROID_HOME` / `ANDROID_SDK_ROOT` = `$HOME/android-sdk` (SDK platform 34 +
  build-tools 34.0.0 + platform-tools). `local.properties` is git-ignored; if it
  is missing, Gradle falls back to `ANDROID_HOME`.

Standard commands (run from repo root):

- Build:  `./gradlew :app:assembleDebug` (APK at `app/build/outputs/apk/debug/`)
- Test:   `./gradlew :app:testDebugUnitTest` (JUnit + Robolectric, JVM-only)
- Lint:   `./gradlew :app:lintDebug`

Running the app end to end:

- There is **no `/dev/kvm`** in the cloud VM, so a hardware-accelerated Android
  emulator does not work here. The reliable way to exercise the app's UI + core
  cleaning flow headlessly is the Robolectric `MainActivityTest`, which
  launches the real Compose `MainActivity`, taps "Self test", and verifies the
  noise RMS drops and a cleaned WAV is produced. To run on a real screen, use a
  physical device or a KVM-enabled machine and `./gradlew :app:installDebug`.
- The in-app **"Self test"** button runs the full cleaning pipeline on a
  deterministic noisy buffer, so the core functionality can be demonstrated
  without microphone hardware.

First Gradle invocation downloads AGP/Kotlin/AndroidX artifacts; subsequent runs
are cached in the Gradle user home.
