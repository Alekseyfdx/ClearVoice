# ClearVoice

Android приложение для очистки голоса с помощью WebRTC.

## Особенности
- Запись голоса (с NoiseSuppressor, AEC, AGC)
- Загрузка аудио (WAV)
- Очистка с помощью WebRTC-эффектов и программного фильтра
- Сохранение и шаринг результата

## Сборка

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk`