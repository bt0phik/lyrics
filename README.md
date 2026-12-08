# LyricPulse — Живой виджет текста музыки

Android-приложение с настраиваемым виджетом для главного экрана, который в реальном времени двигает строки текста и подсвечивает слова под музыку с использованием публичных музыкальных API (**iTunes Search**, **Deezer**, **LRCLIB**).

## Как собрать APK на GitHub

В репозиторий добавлен готовый GitHub Actions workflow (`.github/workflows/build-apk.yml`), который автоматически собирает **Debug** и **Release** APK:

1. Загрузите проект в свой репозиторий на GitHub (например, через кнопку экспорта/GitHub в интерфейсе).
2. Откройте репозиторий на GitHub и перейдите во вкладку **Actions**.
3. Workflow **Build Android APK** запустится автоматически при каждом `push` в `main`/`master` — либо нажмите **Build Android APK → Run workflow**, чтобы запустить сборку вручную.
4. После завершения сборки откройте запуск и скачайте готовые файлы из раздела **Artifacts → LyricPulse-APK** (`LyricPulse-debug.apk` и `LyricPulse-release.apk`).
5. При создании тега вида `v1.0.0` APK-файлы автоматически прикрепятся к **GitHub Releases**.

### Своя подпись Release APK (опционально)

По умолчанию GitHub Actions подписывает `Release APK` временным CI-ключом (этого достаточно для установки на устройство). Для публикации обновлений с постоянным ключом добавьте в **Settings → Secrets and variables → Actions** секреты:
- `UPLOAD_KEYSTORE_BASE64` — ваш `.jks` файл с алиасом `upload`, закодированный в base64
- `STORE_PASSWORD` — пароль хранилища
- `KEY_PASSWORD` — пароль ключа
