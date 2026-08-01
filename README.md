# ClearVoice

Android приложение для очистки голоса с помощью WebRTC.

## Особенности
- Запись голоса с WebRTC-эффектами (NoiseSuppressor, AEC, AGC)
- Загрузка WAV-файлов
- Программная очистка (high-pass + noise gate)
- Воспроизведение и шаринг результата
- Встроенный self-test на синтетическом сигнале

## Сборка

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk`