# Validation report

## 1.0.1-beta1 (release numbering)

Debug code 114 passed 103 JVM tests and Lint. Numeric beta comparison treats 1 and 01 as equal and accepts both 1 to 02 and 01 to 2 with pre-releases enabled. The earlier beta labels below refer to internal device builds.

## 1.0.1-beta6

Debug code 113 passed 102 JVM tests and Lint (0 errors, 71 warnings). ADB confirmed installation. The updated button appearance needs visual verification.

## 1.0.1-beta5

Debug code 112 passed assembly, JVM tests and Lint (0 errors, 71 warnings). ADB confirmed installation. In beta4 the recorder reported pause and resume transitions. These events alone do not verify audio and video playback.

## 1.0.1-beta4

Debug code 111 passed 102 JVM tests. Lint reported 0 errors and 71 warnings. ADB confirmed installation and both recorder controls measured 156 by 156 px on the test phone. The timer text view reported different positions during transitions. A view location alone does not establish glyph clearance in every frame.

## 1.0.1-beta3

Debug code 110 passed 102 JVM tests. Lint reported 0 errors and 71 warnings. Tests include stale stop rejection, elapsed time, dropped audio and video during pause, keyframe gating and repeated cuts. ADB confirmed loading in SystemUI and Screen Recorder, active-only insertion and two 156 px square targets with native timer resources. Layout bounds alone do not verify visibility or playback.

## 0.6.52

Debug code 107 passed all 97 JVM tests. Lint reported 0 errors and 66 warnings. Tests cover patch, minor, major and numeric beta ordering, draft exclusion, GitHub pre-release flags and stable promotion. ADB confirmed installation. The unauthenticated release API returned HTTP 404 while the repository was private. Opening a live update from the dialog remains unverified.

## 0.6.51

Debug code 106 passed 94 JVM tests. Lint reported 0 errors and 66 warnings. All 17 reference liquid values matched the active device preferences. Tests cover spring reconstruction and liquid preference round trips. ADB confirmed installation and unchanged checksums for both active and saved Custom preferences. Profile switching was not exercised on the phone.

## 0.6.50

The user confirmed consistent spacing on repeated Clock returns with music active. Device logs showed a native refresh after five consecutive occupied returns. Three settled samples measured 24 px, including two with the primary ending at 754 px and the timer starting at 778 px.

Debug code 105 built locally. All 92 JVM tests passed. Lint reported 0 errors and 66 warnings. ADB confirmed installation and hook registration after SystemUI restarted. The JVM suite does not exercise Xiaomi view layout.

## 0.6.49

Debug code 104 passed the JVM suite and Lint. Moving-pair tests cover default and high-viscosity timing at 60–144 Hz. ADB confirmed installation and liquid hook registration.

## 0.6.48

Debug code 103 passed assembly, JVM tests and Lint. ADB confirmed installation and liquid hook registration. The maximum setting has not been visually assessed.

## 0.6.47

Debug code 102 passed 92 tests and Lint. The new test checks center preservation and bounded shrink past the swipe threshold. ADB confirmed installation and callback registration. Visual behavior on release and cancellation remains pending.

## 0.6.46

The previous recording showed a narrow connection around 1.43–1.48 s and detached tips by 1.51 s. All 91 JVM tests and Lint passed. A moving-pair regression covers default and high-viscosity settings at 60, 90, 120 and 144 Hz, including recoil and a continuous detached tail. ADB confirmed installation and hook registration. Visual verification is pending.

## 0.6.45

Debug code 100 passed 90 JVM tests and Lint. Tests cover synchronized press geometry through 12%, pulse growth and first entry overshoot at three speeds. ADB confirmed installation and SystemUI registered the press, fullscreen and liquid hooks. Visual assessment is pending.

## 0.6.44

Debug build, JVM tests and Lint passed. Regression cases cover both directions with one activity, restoration priority, different sample counts during collapse, and no reappearance on recoil. Device assessment of the final fade remains pending.

## 0.6.43 first capsule and launcher icon

Debug code 98 passed assembleDebug, testDebugUnitTest and lintDebug. ADB confirmed version 0.6.43-experimental and both windowReturn and liquid hooks loaded after SystemUI restart. All five adaptive foreground sizes were checked. At the previous 323 by 103 px starting bounds, the analytic first peak moves from 173 to 189 ms and horizontal overshoot from 4.31% to 6.07%. These are model predictions. Visual verification on the launcher and during fullscreen return is pending.

## 0.6.42 first capsule

The new regression test covers delayed and missing compact draws at 60, 90, 120 and 144 Hz. It checks visibility at arrival and eventual handoff. Actual visual continuity and OS-hidden music behavior require phone confirmation.

## Current UI build: 0.6.41, code 96 - 13 December 2026

- Local assembleDebug and lintDebug: PASS. No emulator used.
- Fresh app/build/outputs/apk/debug/app-debug.apk copied to dist/HyperLiquid.apk, installed with adb install -r, and MainActivity opened successfully on the connected phone.
- Actual 0.6.40 phone screenshot showed flat top controls. Pinned Miuix 0.9.5-rc05 source confirmed GlassIconButton inherits header material and supports the standard bloom rim. 0.6.41 restores that rim and theme-aware lighting. The user confirmed the result was acceptable.
- Four-page HorizontalPager, top restart confirmation and current package-version display compile and pass Lint. No claim of an automated end-to-end gesture test. SystemUI restart behavior reuses the existing root operation; no restart was necessary for this UI-only update.
- Hook/physics implementation remains the user-selected 0.6.38 behavior.
- Workflow actionlint: PASS. Python CI-metadata suite: 7 tests PASS, including short versions, suffixes and empty-version routing.
- No new GitHub build/release was triggered for this update; source commits use [skip ci].

## Production workflow evidence

| Run | Observed outcome |
| --- | --- |
| 49042348043 | Failed old version validation for input 1. Fixed by accepting one to three numeric components and supported suffixes. |
| 49042524598 | Version and key decode passed; build failed because testReleaseUnitTest does not exist in this AGP configuration. |
| 49042850627 | Build and publication succeeded using :app:assembleRelease :app:testDebugUnitTest :app:lintRelease. apksigner verified APK Signature Scheme v2. Gradle reported BUILD SUCCESSFUL in 3m20s; setup-gradle restored cached inputs and 9 tasks were FROM-CACHE. |

The user deleted the successful test v1 release and tag afterward and explicitly requested no republication. That deletion is not an outstanding CI failure. Signed CI output is Release only; debug JVM test classes do not imply a Debug APK was produced. Future release asset filename is HyperLiquid.apk.

Release signing configuration was also validated locally with missing-key failure and a non-production validation/signingReport check, without building a local Release APK. No production key was generated by the agent or committed. Configuration cache is disabled. A cache hit is evidence of reuse, not a controlled speedup benchmark.

## Current physics and integration evidence

Latest shared-kernel suite before these UI-only changes: 86 JVM tests passed for 0.6.38. The UI update does not alter that shared code. That historical pass is separate from the current assembleDebug/Lint run.

Covered calculations include analytic underdamped/critical/overdamped motion, frame-rate-independent sampling at 60/90/120/144 Hz, velocity continuity on retargeting, repeated retargeting without non-finite values, bounded rubber, collapse geometry, fixed-tempo connected-width evolution, inverse SDF neck/endpoint solving, detached-tip completion and no-rejoin behavior. These tests validate calculations, not perceived phone smoothness.

The 0.6.36 endpoint regression sampled the actual zero contour with 0.002 px tolerance; detached tips remained visible initially and retracted below 0.02 px. The 0.6.34 regressions failed before the corresponding fixes and passed afterward. Native capsule placement and final on-screen shader composition still require device assessment.

scripts/verify_apks.py inspects exact DEX signatures and Modern LibXposed packaging against the available vendor inputs. Previous shared/hook builds passed those checks. Vendor hashes are offline artifact identities, never a runtime allowlist. No new hook signatures were added in this UI change.

## Physical-phone acceptance and limitations

| Version/scenario | Evidence |
| --- | --- |
| 0.6.38 split tuning | User still reported a concern, then explicitly chose to leave it. Do not label it resolved. |
| 0.6.33 music/timer/stopwatch | User confirmed bridges in both tested same-package/card-return-adjacent cases. All possible 3+ queues remain unverified. |
| 0.6.32 secondary underlap | User confirmed early emergence beneath Main without covering digits. |
| 0.6.30 card return and hide-all | User confirmed continuous rightward card-return movement and hiding both activities. |
| 0.6.27 layout/rubber/rim | User confirmed correct left background width, no capsule collision and no lingering false neck. |
| 0.6.25 restore | User confirmed primary-right restores the hidden secondary. |
| 0.6.0-0.6.24 fullscreen and gesture iterations | Runtime hooks and multiple phone recordings drove fixes. Early flashing, missing blur and incorrect slot selection were real regressions, not accepted final behavior. Current exterior blur is backdrop sampling, not reconstruction of app pixels outside its crop. |
| 0.5.18 fixed bridge tempo | User accepted constant tempo independent of duration controls. |
| 0.5.4 detached tips | User confirmed no freezing before disappearance. Later narrow-neck concerns required further iterations. |
| 0.4.13 hold growth | User confirmed visible, synchronized slight enlargement and small-circle rebound. |
| 0.4.9 timer collapse | User confirmed content/contour synchronization. |
| 0.4.5 transparency/flash | User confirmed opaque expanded card without the observed flash. Camera-height relocation was later explicitly reverted. |
| 0.3.1 presets | User confirmed Snappy/Silky speed differences after reselecting presets; this does not certify every transition. |
| 0.2.4 loader | Phone logs after reboot/LSPosed recovery confirmed hook registration and native transitions. Successful injection alone did not establish visual quality. |

Earlier 0.1.x AOSP UI checks predate the current interface and the user's no-emulator rule; they are not validation of the current Glass UI. No emulator is used for current work.

No controlled FPS, Perfetto, thermal, power or GPU measurements have been taken. Mathematical refresh-rate coverage is not measured display performance. Calls, privacy indicators, rotation, lockscreen, power-saving and every multi-activity ordering have not been comprehensively certified. Build success and user acceptance of individual scenarios do not establish bootloop safety or complete HyperOS compatibility. See COMPATIBILITY.md and REVERSE_ENGINEERING.md for actual boundaries.

Debug 0.6.42 code 97 passed 87 JVM tests and Lint. Installation and SystemUI reload succeeded. Two DeskClock returns logged occupied=false and alpha=1.0 at arrival. Compact drawing began within 1 ms in both logs and handoff ended after 52 callbacks. These timestamps measure dispatch, not screen presentation.
