# Kord

Kord — клиент для музыкального сервера **Kordinator**. В приложении доступны каталог музыки, поиск, страницы исполнителей и альбомов, плейлисты, избранное, очередь воспроизведения и панель администратора. Клиент подключается к уже запущенному серверу Kordinator; сервер и музыкальная библиотека в этот репозиторий не входят.

## Поддерживаемые варианты

Проект содержит следующие цели сборки:

- **Android** — приложение с минимальной версией Android 10 (API 29).
- **Desktop (JVM)** — Gradle-конфигурация упаковки для Windows (MSI), macOS (DMG) и Linux (AppImage).
- **Web** — браузерные сборки Kotlin/JS и Kotlin/Wasm.

Состояние функций зависит от платформы: в Android и web используется заглушка аудиоплеера, поэтому воспроизведение там не реализовано. Рабочий потоковый аудиоплеер находится в desktop JVM-реализации.

## Подключение к Kordinator

Запустите и настройте сервер Kordinator отдельно. В стартовом экране Kord укажите адрес сервера (схема `http://` или `https://`, имя хоста и при необходимости порт), например `https://music.example.org`. Указывайте корневой адрес, без `/api/v1`: клиент обращается к REST API по адресу `/api/v1`.

При первом подключении приложение проверяет сервер через `/api/v1/health`. Если на сервере ещё не создан администратор, Kord предлагает выполнить первоначальную настройку. Для создания первого администратора сервер принимает имя пользователя из 3–64 латинских букв, цифр, точек, дефисов или подчёркиваний и пароль длиной от 12 символов. В остальных случаях войдите под существующей учётной записью Kordinator.

Администратор может управлять пользователями и библиотеками, запускать сканирование библиотек и просматривать состояние сервера и активность прослушивания. Пути музыкальных папок должны быть доступны **серверу** Kordinator.

## Сборка и запуск

Для запуска Gradle требуется JDK 21: эта версия задана в `gradle/gradle-daemon-jvm.properties`. Это настройка JVM самого Gradle, а не Kotlin toolchain; Android-приложение и JVM-код модуля `shared` компилируются с целевой JVM 11. Для Android также установите Android SDK; параметры `compileSdk` и `targetSdk` — 36, `minSdk` — 29. Для браузерных запусков потребуется установленный браузер.

Из корня репозитория выполните нужную команду:

```bash
# Android: собрать debug APK
./gradlew :androidApp:assembleDebug

# Desktop JVM: запустить приложение
./gradlew :desktopApp:run

# Desktop JVM: собрать установочный пакет для текущей ОС
./gradlew :desktopApp:packageDistributionForCurrentOS

# Linux: собрать единый переносимый файл .AppImage (нужен appimagetool)
./gradlew :desktopApp:packagePortableAppImage

# Web: запустить в браузере Kotlin/Wasm
./gradlew :webApp:wasmJsBrowserDevelopmentRun

# Web: запустить в браузере Kotlin/JS
./gradlew :webApp:jsBrowserDevelopmentRun
```

Сборки Android и web можно запускать без сервера, но для работы с каталогом и аккаунтом нужен доступный сервер Kordinator. В текущем `AndroidManifest.xml` не объявлено разрешение `INTERNET`, поэтому сетевое подключение Android-клиента этим проектом пока не настроено. На desktop для звука требуется установленная нативная библиотека **VLC / libVLC**, которую VLCJ обнаруживает через `NativeDiscovery`; одной Java-зависимости VLCJ недостаточно.

Задача `packagePortableAppImage` собирает настоящий single-file AppImage из Linux app image, созданного Compose/jpackage. Она включает AppRun (запускает бинарник `Kord`), desktop-файл, иконку, JVM runtime и библиотеки приложения; ничего не устанавливает в систему. Для неё требуется установленный [appimagetool](https://github.com/AppImage/appimagetool), доступный через `PATH`. Если бинарник находится в другом месте, задайте `APPIMAGETOOL=/полный/путь/к/appimagetool`. Результат появится в `desktopApp/build/distributions/Kord-1.0.0-<arch>.AppImage` (`<arch>` is `x86_64` or `aarch64` for the current host)..

Для Windows используйте `gradlew.bat` вместо `./gradlew`.

## Структура проекта

- `shared/` — общий интерфейс, сетевой клиент Kordinator, модели и платформенные реализации.
- `androidApp/` — Android-приложение.
- `desktopApp/` — приложение Compose Desktop и конфигурация дистрибутивов.
- `webApp/` — браузерная точка входа для JS и Wasm.

Версии Kotlin, Compose Multiplatform, Android Gradle Plugin и библиотек указаны в `gradle/libs.versions.toml`.
