# Сборки, ключ и GitHub Release

Локально по умолчанию собирается **Debug**. GitHub Actions собирает только **подписанный Release**. Анимации остаются как в 0.6.38; 0.6.39 меняет иконку и сборочную инфраструктуру.

## Создать постоянный JKS на Windows

Выполни в PowerShell. Команда интерактивно попросит пароль; не помещай его в командную строку. Для пароля ключа можно нажать Enter, чтобы использовать пароль хранилища.

```powershell
$keytool = 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe'
$key = Join-Path $env:USERPROFILE 'HyperLiquid-release.jks'
& $keytool -genkeypair -v -storetype JKS -keystore $key -alias hyperliquid -keyalg RSA -keysize 4096 -validity 10000 -dname 'CN=HyperLiquid, O=wectazz'
if ($LASTEXITCODE -ne 0) { throw 'Key generation failed' }
[IO.File]::WriteAllText("$key.base64", [Convert]::ToBase64String([IO.File]::ReadAllBytes($key)), [Text.UTF8Encoding]::new($false))
```

Результат: `%USERPROFILE%\HyperLiquid-release.jks` и `HyperLiquid-release.jks.base64`. Base64 — тот же секретный ключ в текстовой форме. Храни JKS и пароли в резервной копии и используй **один ключ** для последующих Release. Не коммить их. Сгенерированный ключ в рамках этой задачи не создаётся автоматически и не отправляется в чат.

## GitHub Secrets

Открой [Settings → Secrets and variables → Actions](https://github.com/wectazz/HyperLiquid/settings/secrets/actions) и добавь repository secrets:

| Secret | Значение |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Содержимое `HyperLiquid-release.jks.base64` |
| `ANDROID_KEYSTORE_PASSWORD` | Пароль JKS |
| `ANDROID_KEY_ALIAS` | `hyperliquid` |
| `ANDROID_KEY_PASSWORD` | Пароль ключа; совпадает с паролем JKS, если выбрано Enter |

Текст Base64 можно скопировать без вывода в терминал:

```powershell
Get-Content (Join-Path $env:USERPROFILE 'HyperLiquid-release.jks.base64') -Raw | Set-Clipboard
```

Эти секреты нужны даже для ручного запуска с пустой версией: GitHub всегда собирает подписанный Release. Нет unsigned/debug fallback. Ключ декодируется только во временную папку runner, удаляется в `always()` и не включается в artifacts. Gradle читает путь/пароли из окружения, в исходниках паролей нет.

## Запуск

Открой [Actions → Build & Release](https://github.com/wectazz/HyperLiquid/actions/workflows/build-release.yml), нажми **Run workflow**.

| Поле | Результат |
| --- | --- |
| `version` пустое или пробелы | Подписанный Release APK в artifacts; GitHub Release и тег **не создаются**, даже при включённом Pre-release |
| `version = 0.6.39` | APK получает эту versionName; создаётся тег `v0.6.39` и GitHub Release |
| `prerelease = true` | При заполненной версии GitHub Release помечается Pre-release и не становится Latest |
| `version_code` пустое | Android versionCode берётся из `gradle.properties` |
| `version_code` заполнено | Положительное число до 2100000000 задаёт versionCode APK; для следующих обновлений увеличивай его |

Версии `1`, `1.0`, `1.0.0`, `1.0.1` и варианты с суффиксом (`1-beta.1`, `1.0.1-beta`, `1.0.1-beta1`, `1.0.1-beta12`, `1.0.1-beta.2`, `1.0.1-beta-3`) допустимы и сохраняются без добавления нулей. Префикс `v` в версии допустим. Суффикс beta не включает Pre-release автоматически: это определяет checkbox. Значение проверяется до сборки и передаётся через environment/аргументы, не вставляется в shell-код. При push в `main` собирается подписанный Release с версией проекта, без публикации. Уже существующий тег не перезаписывается; выбери новую версию. Если тег успел создаться, а публикация прервалась, проверь состояние тега/Release перед повтором.

Проверки CI: `:app:assembleRelease :app:testDebugUnitTest :app:lintRelease`, затем `apksigner verify`. В закреплённой конфигурации AGP JVM-тесты доступны через testDebugUnitTest; эта задача собирает тестовые классы, а не Debug APK. В artifacts и Releases загружается только подписанный Release. В artifacts: подписанный `HyperLiquid-<version>.apk`, `SHA256SUMS.txt` и отдельные отчёты. Суммы — сведения об артефакте, не runtime-блокировка APK. Релиз публикуется только после успешной сборки; write-доступ к repository contents есть только у release job.

## Локальный Debug

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat --gradle-user-home D:\HyperLiquid\tools\gradle-home assembleDebug testDebugUnitTest lintDebug
Copy-Item app\build\outputs\apk\debug\app-debug.apk dist\HyperLiquid.apk -Force
```

Ключ Release для этого не нужен. Если пользователь просит локальный APK, выдаётся Debug; локальный Release в обычной работе не собирается. Исходная версия: `hyperliquidVersionName`/`hyperliquidVersionCode` в `gradle.properties`; workflow может передать `-P` overrides.

Первый Release с новым ключом не обновит уже установленный Debug: Android требует одинаковую подпись при обновлении. Для перехода понадобится удалить Debug, после чего установить Release. Не меняй production key между последующими релизами.

## Проверки инфраструктуры

`python -m unittest discover -s scripts -p test_ci_metadata.py` проверяет пустую версию, Pre-release, routing push/manual, versionCode и недопустимые входы. Workflow дополнительно проверен actionlint. Проверка Gradle signingConfig выполнена через `validateReleaseSigning`/`signingReport` без создания локального Release; реальная production-подпись проверяется в CI после добавления Secrets. Локальная Debug-сборка не заменяет проверку успешного CI run.

Перегенерация размеров иконки: `python scripts/generate_icons.py` (нужен Pillow). Исходник — `artwork/hyperliquid.png`; legacy drawables 48/72/96/144/192 px, adaptive foreground 108/162/216/324/432 px, фон чёрный, monochrome поддерживается.

Основание: [GitHub workflow inputs](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax#onworkflow_dispatchinputs), [gh release create](https://cli.github.com/manual/gh_release_create), [Android signing configuration](https://developer.android.com/build/build-variants#signing).

## Кэш сборки

`gradle/actions/setup-gradle` сохраняет Gradle User Home между запусками: wrapper, зависимости, скомпилированные build scripts и local build-cache. В gradle.properties включены `org.gradle.caching=true`, `org.gradle.parallel=true`, `kotlin.incremental=true`. Это работает локально и в CI; заметный выигрыш зависит от совпадения входов и прогретого кэша. Первый запуск остаётся холодным. Configuration cache не включён, production key в cache/artifacts не помещается.

ccache предназначен для C/C++-компиляции; текущий проект Kotlin/Compose не имеет такого compilation pipeline. Перевод проекта на Bazel не выполнялся. Основание: [Gradle Build Cache](https://docs.gradle.org/current/userguide/build_cache.html), [setup-gradle cache](https://github.com/gradle/actions/blob/main/docs/setup-gradle.md), [ccache](https://ccache.dev/).
