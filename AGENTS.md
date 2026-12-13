# Working on HyperLiquid

## User preferences

- Never launch an emulator. The user evaluates appearance on a physical phone; provide a freshly built APK after changes.
- Build the UI with Compose Miuix and the actual Glass APIs in the pinned version. Verify names and signatures in that version's documentation/source; do not infer APIs from screenshots.
- Do not restore the UI preview removed at the user's request after 0.5.0. Offline technical frame sequences for mathematical validation are allowed outside the app UI.
- No outlines on settings panels or dialogs. Keep a visible 12 dp gap between dialog buttons.
- Support HyperOS 4 only. Never commit vendor APKs or decompiled sources.
- Keep every repository Markdown file in English, including README, technical notes, this file and release instructions. This supersedes the earlier requirement for Russian technical documentation. App UI localization is independent.
- Maintain README.md, CHANGELOG.md, COMPATIBILITY.md, REVERSE_ENGINEERING.md and TEST_REPORT.md according to actual implementation and evidence.
- Do not trigger GitHub builds or workflow_dispatch yourself. Use [skip ci] on source pushes unless the user explicitly requests a remote build.
- GitHub: private repository wectazz/HyperLiquid, branch main. The user authorizes pushing source changes there.
- Keep only Stock, iOS Reference and Custom profiles. Save custom settings separately. Deliver an APK/LSPosed module, not a separate KernelSU module.
- Do not restore the camera-level expanded-card placement reverted in 0.4.6 without a new request.
- Text and content must move with the island as one block. Do not counter-scale children or compensate their translation independently.
- Full 3+ activity compatibility is not certified. Version 0.6.33 fixes the tested music/timer/stopwatch scenario through native content identities and a pinned scene pair. The user confirmed both tested missing-bridge cases; that is not proof of every queue/gesture transition.

## Implementation constraints

- Modern LibXposed API 102, compileOnly. No Legacy API.
- Modify the actual SystemUI island; never add a system-overlay app.
- The user explicitly permits SDF geometry within the original HyperIsland window. Suppress native fills/inner outlines only during the owned rendering pass; do not add a parallel background/window. Preserve Xiaomi content and activity logic. Restore original rendering on errors and in finally.
- Bridges are allowed after release for completed merge/split transitions and for automatic transitions. Never start one under the finger, during ordinary holding, or during card expansion/collapse. Recoil must not reconnect already separated bodies.
- Bridge tempo is fixed independently of general/local duration and the obsolete bridgeDuration. Do not restore a separate duration slider without a new request.
- Keep the constant-speed analytic width governor introduced in 0.6.26. Pressure, radius, tip and capsule springs remain physical. Signed rubber preserves velocity through direction changes.
- Since 0.6.27, synchronize native Big layout and clip on a Small-role change using bigIslandChangedAnimation, outside touch/expanded/fullscreen handoff. Do not restore the short left background. Right rubber is bounded by the neighbor gap. The inset gradient-normalized outline must not leave a false rim bridge. The user confirmed all three fixes.
- Any native appearance of a second compact activity, including Recents, may start the automatic bridge. A returning fullscreen activity uses the right slot when the main slot is occupied. The earlier secondary-to-primary fullscreen exception was explicitly cancelled. Ordinary expanded-card return remains separate.
- When there is only one activity and no hidden secondary, swiping the primary either way hides it. Preserve primary-right restoration when another activity is hidden.
- Gestures: secondary left hides it in native Hidden; primary right restores a hidden secondary. If Small is empty and Hidden exists, primary left hides the last visible primary too. Right over the native default-camera area restores the primary; another primary-right restores a secondary. Unavailable actions only rubber. Never stop the hidden activity. The older primary-left restore rule was cancelled.
- Ordinary expanded-card return uses the continuous native Big-to-Small rightward slide. Do not add Arrival, bridge, reveal waits or alpha delays. Track live compact animations and refresh the appearance baseline. A new explicit compact commit may interrupt the previous card's settling block; it is not itself a card return.
- Since 0.6.32, returning Small emerges beneath Main: native alpha from the start, Z below Main, and an owned rounded underlap mask on the original BackgroundView only while overlapping. Remove the owned mask/Z on exit or role change. Do not apply this extra mask to the accepted ordinary card-return path. Do not restore late reveal or a vertical cover cut. The user confirmed underlap, card return and hide-all.
- Primary enlargement starts smoothly from rest; no initial/additive velocity kick that jumps the size. Stop pulsing a root when it becomes secondary. Fullscreen landing and completed merges/splits should produce a noticeable bounded primary growth.
- A fullscreen app surface shrinks uniformly. Blur covers its content and a soft exterior halo. Do not describe a shadow or backdrop-only exterior blur as reconstructed app pixels outside the window.
- No APK hash allowlist or hash-based hook blocking. Use known classes/exact signatures and preserve unsupported native behavior.
- Never claim HyperOS runtime or visual verification when only compilation/static analysis was performed.
- Glass panels must not record themselves into their own blur backdrop. Record opaque panel background separately from page content used by bars/popups.
- Do not add empty settings without behavior.
- Retain the user-selected 0.6.38 animation behavior unless requested otherwise. The user ended split tuning despite a remaining visual concern; do not claim that concern was resolved.
- Current extra native spacing is +4 dp. Manual merge waits at least 12 ms after release and for gap <= min(mergeThreshold + 0.08, length). There is no forced joined state at begin and no special mergeFormation spring.
- Connected NECK_RESPONSE is fixed at 0.18 s. Detached endpoint reach uses inverse SDF and analytic tipRetraction, base response 0.14 s. Do not multiply detached smoothing by handoff again. In the last 20%, retarget to -0.08 inside the original fill while preserving velocity; external reach is bounded at zero. Keep the no-rejoin cap and residual-based native handoff.

## Builds, signing and artifacts

- Local APK builds are Debug, including requests to build an APK. GitHub artifacts are signed Release. An empty workflow version creates no GitHub Release; Pre-release only matters when a version is supplied.
- GitHub runs :app:assembleRelease, :app:testDebugUnitTest and :app:lintRelease. This pinned AGP configuration has no testReleaseUnitTest task. JVM debug test classes are not a Debug APK; do not add assembleDebug to CI.
- Do not generate or publish a production JKS without a separate instruction. Signing comes from repository Secrets; see docs/RELEASING.md.
- Gradle Build Cache, parallel execution and Kotlin incremental compilation are enabled. setup-gradle persists Gradle User Home across CI runs. Do not claim a measured cache speedup without observing one.

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat --gradle-user-home D:\HyperLiquid\tools\gradle-home assembleDebug testDebugUnitTest lintDebug
```

These paths are specific to the development Windows machine. Configure JDK/SDK separately elsewhere.

- User APK: dist/HyperLiquid.apk. Copy it from app/build/outputs/apk/debug/app-debug.apk before delivery.
- Source archive: dist/HyperLiquid-source.zip, generated from the current Git commit. Exclude tools, analysis, keys, SDK settings and vendor APKs.
- Small UI changes need build and Lint; run physics tests when shared code changes or during general build verification. Do not use an emulator for verification.
