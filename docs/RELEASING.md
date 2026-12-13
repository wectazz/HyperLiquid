# Builds, signing and GitHub Releases

Local APK builds are **Debug**. GitHub Actions produces **signed Release** APKs. Version 0.6.39 changes artwork/build infrastructure; the user-selected 0.6.38 island behavior is retained.

## Create a permanent JKS on Windows

Run in PowerShell. keytool prompts for passwords; do not put production passwords in command arguments. At the key-password prompt, Enter reuses the keystore password.

```powershell
$keytool = 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe'
$key = Join-Path $env:USERPROFILE 'HyperLiquid-release.jks'
& $keytool -genkeypair -v -storetype JKS -keystore $key -alias hyperliquid -keyalg RSA -keysize 4096 -validity 10000 -dname 'CN=HyperLiquid, O=wectazz'
if ($LASTEXITCODE -ne 0) { throw 'Key generation failed' }
[IO.File]::WriteAllText("$key.base64", [Convert]::ToBase64String([IO.File]::ReadAllBytes($key)), [Text.UTF8Encoding]::new($false))
```

Files are written to `%USERPROFILE%\HyperLiquid-release.jks` and the adjacent `.jks.base64` file. Base64 contains the same private key in text form. Back up the JKS/passwords and reuse the same production certificate for future releases. Do not commit them. The agent does not generate or upload a permanent signing key automatically.

## Repository secrets

Open [Settings > Secrets and variables > Actions](https://github.com/wectazz/HyperLiquid/settings/secrets/actions) and configure:

| Secret | Value |
| --- | --- |
| ANDROID_KEYSTORE_BASE64 | Contents of HyperLiquid-release.jks.base64 |
| ANDROID_KEYSTORE_PASSWORD | JKS password |
| ANDROID_KEY_ALIAS | hyperliquid |
| ANDROID_KEY_PASSWORD | Key password; same as JKS password if Enter was used |

Copy Base64 without printing it to the terminal:

```powershell
Get-Content (Join-Path $env:USERPROFILE 'HyperLiquid-release.jks.base64') -Raw | Set-Clipboard
```

All four secrets are required even when workflow version is empty: GitHub always builds signed Release. There is no unsigned/debug fallback. The key is decoded only under RUNNER_TEMP, removed in an always() step, and excluded from artifacts. Gradle reads signing settings from environment variables, not committed passwords.

## Running the workflow

Open [Actions > Build & Release](https://github.com/wectazz/HyperLiquid/actions/workflows/build-release.yml), then **Run workflow**.

| Input | Result |
| --- | --- |
| Empty/whitespace version | Signed Release APK artifact only; no GitHub tag or Release, even if Pre-release is selected |
| version = 1 or 0.6.39 | APK versionName uses that exact value; creates v1 or v0.6.39 and a GitHub Release |
| prerelease = true | With a supplied version, marks the GitHub Release as Pre-release and does not make it Latest |
| Empty version_code | Uses the project default from gradle.properties |
| Explicit version_code | Integer 1-2100000000 used as APK versionCode; increase it for later updates |

Supported examples: `1`, `1.0`, `1.0.0`, `1.0.1`, `1-beta.1`, `1.0.1-beta`, `1.0.1-beta1`, `1.0.1-beta12`, `1.0.1-beta.2`, `1.0.1-beta-3`. Optional leading `v` is removed from versionName and restored for the Git tag. Values are preserved without adding zeros. A beta suffix does not automatically select Pre-release; the checkbox controls it. Wildcards are examples of a naming pattern, not literal tag characters.

Inputs are validated and passed through environment variables/quoted arguments, not interpolated into shell code. A push to main builds signed Release using project defaults without publishing. Existing tags are not overwritten. If tag creation succeeded but publication was interrupted, inspect the tag/Release before retrying.

CI tasks are `:app:assembleRelease :app:testDebugUnitTest :app:lintRelease`, followed by `apksigner verify`. This pinned AGP configuration exposes JVM unit tests only for debug. That task builds test classes, not a Debug APK; artifacts and Releases contain only the signed Release APK.

Artifacts include HyperLiquid.apk, SHA256SUMS.txt and separate reports. Checksums describe distributed files; they are not runtime APK hash gates. Publication depends on a successful build, and contents:write is granted only to the release job.

## Local Debug

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat --gradle-user-home D:\HyperLiquid\tools\gradle-home assembleDebug testDebugUnitTest lintDebug
Copy-Item app\build\outputs\apk\debug\app-debug.apk dist\HyperLiquid.apk -Force
```

No Release key is required. Requests for a local APK produce Debug; do not build a local Release by default. Project versions are hyperliquidVersionName/hyperliquidVersionCode in gradle.properties, overridable with -P by CI.

A Release signed with a new certificate cannot update an installed Debug APK. Android requires the same certificate for updates: uninstall Debug before the first production Release installation. Reuse that production key for subsequent releases.

## Caching and validation

setup-gradle persists Gradle User Home across CI runs: wrapper distributions, dependencies, compiled build scripts and the local build-cache. gradle.properties enables org.gradle.caching, org.gradle.parallel and kotlin.incremental. Benefits depend on matching inputs and a warm cache; a cold run still downloads/builds. Configuration cache is not enabled. The decoded production key is outside cached/artifact paths.

ccache targets C/C++ compilation, absent from this Kotlin/Compose pipeline. No Bazel migration is performed. See [Gradle Build Cache](https://docs.gradle.org/current/userguide/build_cache.html), [setup-gradle caching](https://github.com/gradle/actions/blob/main/docs/setup-gradle.md), and [ccache](https://ccache.dev/).

Run `python -m unittest discover -s scripts -p test_ci_metadata.py` for routing/version tests. actionlint validates the workflow. Signing configuration was checked locally using validateReleaseSigning/signingReport without creating a local Release APK. Actual production signing is verified by CI after Secrets are configured; local Debug compilation is not equivalent to a successful CI run.

Regenerate icon densities with `python scripts/generate_icons.py` (Pillow required). Source is artwork/hyperliquid.png; legacy icons are 48/72/96/144/192 px, adaptive foregrounds 108/162/216/324/432 px, with a black background and monochrome support.

References: [workflow inputs](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax#onworkflow_dispatchinputs), [gh release create](https://cli.github.com/manual/gh_release_create), [Android signing](https://developer.android.com/build/build-variants#signing).

The production workflow succeeded in run 49042850627: signed Release, JVM checks, Lint, signature verification and publication. The user subsequently deleted the test v1 release and tag; do not recreate them. Future remote builds must be requested by the user. Source-only pushes use [skip ci]; do not dispatch Actions automatically. Release asset name is always HyperLiquid.apk.
