# ClearVoice

Android приложение для очистки голоса с помощью WebRTC.

## Особенности
- Запись голоса (с NoiseSuppressor, AEC, AGC на уровне устройства)
- Загрузка аудио (16-bit PCM WAV)
- Программная очистка (high-pass + noise gate)
- Сохранение и шаринг результата
- Self-test демо без микрофона

## Сборка

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk`
