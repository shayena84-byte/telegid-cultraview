# Сборка и проверка APK · Building and verifying the APK

[Русский](../README.md) · [English](../README.en.md) · [Тесты / Tests](TESTING.md)

## Сборка из чистого каталога

Исходники — обычная Java и ресурсы Android. Сборка не извлекает файлы из телевизора. На компьютере не нужны прошивка, закрытая библиотека Cultraview, Gradle или Android Studio. Для запуска нужен совместимый телевизор. Пути отсчитываются от корня репозитория.

**Инструменты:** полный JDK 17 (включая `keytool`), Python 3.9+ без пакетов pip, Android SDK Platform 30 и Build Tools 34.0.0. Установите [Android SDK Command-Line Tools](https://developer.android.com/studio#command-tools) и [Platform Tools](https://developer.android.com/tools/releases/platform-tools) для ADB. Примите лицензии SDK в своей среде. Укажите путь к корню SDK, а не к его подкаталогу.

### Windows / PowerShell

```powershell
git clone https://github.com/shayena84-byte/telegid-cultraview.git
cd telegid-cultraview
$env:ANDROID_SDK_ROOT = "$env:LOCALAPPDATA\Android\Sdk"
& "$env:ANDROID_SDK_ROOT\cmdline-tools\latest\bin\sdkmanager.bat" "platforms;android-30" "build-tools;34.0.0" "platform-tools"
py -3 scripts/build.py
py -3 scripts/check.py
```

### Linux / macOS

```sh
git clone https://github.com/shayena84-byte/telegid-cultraview.git
cd telegid-cultraview
# macOS: export ANDROID_SDK_ROOT="$HOME/Library/Android/sdk"
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
"$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" "platforms;android-30" "build-tools;34.0.0" "platform-tools"
python3 scripts/build.py
python3 scripts/check.py
```

Если инструменты уже распакованы отдельно, передайте путь к `android.jar` и каталог Build Tools. На Windows при ошибке `Illegal byte sequence` у старых утилит Android используйте короткие пути латиницей, например `C:\Android\Sdk`.

```sh
python3 scripts/build.py --platform /path/to/android.jar --tools /path/to/build-tools/34.0.0
```

### Что получится

- `build/telegid-debug.apk` — тестовый APK, подписанный локальным ключом. Команда `adb install -r build/telegid-debug.apk` подходит для устройств, на которых нет версии с чужой подписью.
- `build/debug.p12` — местный тестовый ключ. Сценарий повторно использует его для обновлений. Пароль тестовой сборки общедоступен. Не используйте его для публичных релизов.
- `--unsigned` создаёт `build/telegid-unsigned.apk` для отдельной подписи. Неподписанный пакет установить нельзя. Храните ключ релиза за пределами репозитория. Не отправляйте его в Issues или CI.

**Проверка скачанного файла** / **Verify the download**

```powershell
Get-FileHash .\Telegid-1.3.apk -Algorithm SHA256
```

```sh
sha256sum Telegid-1.3.apk  # macOS: shasum -a 256 Telegid-1.3.apk
apksigner verify --verbose --print-certs Telegid-1.3.apk
```

Сравните сумму со [списком SHA-256](../SHA256SUMS) и сертификат с [данными версии](../CHANGELOG.md). Сверяйте релизный APK, поскольку собственная подпись меняет хеш. Приложение 1.3 имеет `versionCode=4`. Для последующих выпусков с тем же пакетом увеличивайте код и сохраняйте подпись. Принудительная замена APK при несовпадении сертификатов не предусмотрена.

## Build from source

Use a full JDK 17, Python 3.9+ (standard library only), Android SDK Platform 30 and Build Tools 34.0.0. Set `JAVA_HOME` or put the JDK on PATH. The commands above run from a fresh checkout. Substitute your SDK path, use the macOS line instead of the Linux line on macOS, and accept SDK licences locally. With a preinstalled SDK skip the download step. No Gradle, proprietary JAR or connected TV is needed for compilation.

The script compiles UTF-8 Java using Java 8 language features, runs D8 at min API 26, packages the manifest and resources with AAPT, inserts the DEX, aligns to 4 bytes, signs with a local test key and verifies the signature. A legacy Windows SDK may require short ASCII paths. Override the platform and tool directories with `--platform` and `--tools` as shown above.

- `build/telegid-debug.apk` is for local tests. Install with `adb install -r build/telegid-debug.apk` only if your installed copy was signed by the same key or is absent.
- `build/debug.p12` is generated on first use and reused locally. Its password is public. Never use this key for distribution.
- `--unsigned` writes `build/telegid-unsigned.apk` for separate signing. Keep signing material out of source control and public reports. Do not uninstall a differently signed version without first noting your timers.
- Compare the downloaded release with [SHA256SUMS](../SHA256SUMS) and the certificate in the [changelog](../CHANGELOG.md). A different signature changes the APK hash. Matching package names alone do not allow an update. For a new release increment the version code and use the original release key.
- CI builds and verifies a disposable test APK. It does not sign production releases or control real TVs. A successful build does not establish tuner compatibility.

### Сравнение содержимого / Compare package contents

```sh
python3 scripts/check.py build/telegid-debug.apk Telegid-1.3.apk
```

Скрипт сравнивает DEX, ресурсы и манифест, игнорируя подпись и метаданные ZIP. Для побайтного сравнения нужны одинаковые инструменты. Различие требует анализа, само по себе оно не доказывает подмену. / This compares the DEX, resource table, packaged resources and manifest independently of ZIP metadata and signing. Use matching tool versions. Investigate differences before drawing conclusions.
