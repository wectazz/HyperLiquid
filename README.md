# HyperLiquid

Documentation is maintained in English.

An experimental **Modern LibXposed API 102** module for native Xiaomi HyperIsland animations on **HyperOS 4**. Settings use Compose Miuix Glass (`0.9.5-rc05`).

The module changes the real SystemUI island. It does not create an overlay window. During supported compact transitions it temporarily replaces the native background fills with one liquid silhouette; Xiaomi retains content, layout and activity logic; supported compact horizontal gestures follow the user-selected rules below.

## Current behavior — 0.6.43

The first capsule expands as the fullscreen window reaches the camera. Inactive media slots are discarded from the return cache. Visual confirmation is pending.

New supplied icon in all drawable densities, adaptive/round and monochrome variants. The adaptive glyph is 48 dp wide. The first capsule opens slightly more slowly with a stronger rebound. Bridge timing remains at 0.6.38. Local builds are **Debug**; GitHub Actions builds **signed Release**. Gradle Build Cache and incremental compilation are enabled. Empty workflow version means artifact only; a supplied version creates a GitHub Release, with a Pre-release checkbox. Configure the four signing secrets first; see [signing and release instructions](docs/RELEASING.md).

Manual merges wait for capsule approach and at least 12 ms after release; the approach threshold is slightly earlier than in 0.6.37. The bridge alone uses 0.18-second connected narrowing and 0.14-second tip retraction, preserving native capsule movement. The extra native gap remains 4 dp. The user chose to keep this version after reporting a remaining split-animation issue; that visual limitation is not claimed to be fixed.

- Experimental full-screen return transfers the real app surface through the existing SystemUI/launcher protocol. The whole window scales uniformly with analytical position/scale springs; incoming geometry velocities are retained. A transparent effect child blurs content; three wider effect children and a soft shadow blur/soften its surroundings. Effects are removed at handoff. Outer blur reach/radius is 56 screen px, reduced after the 0.6.10 device recording.
- A newly arriving activity uses the existing right slot when the main slot is occupied. Returning from a full-screen app always keeps an occupied main slot and uses the existing right slot, including apps opened from a secondary capsule. Expanding an island card is a separate native path. Second-capsule appearance, including Recents, can start the fixed-tempo bridge; its native root emerges from the primary edge, with content moving as one block. The primary capsule receives a small spring impact. Ordinary expanded-card return uses the native rightward movement without an extra bridge, side-entry or content reveal delay.
- Compact gestures: right capsule → left hides it; main → right restores a hidden activity into a free right slot. When the right activity is already hidden, main → left hides the remaining visible primary too. Swipe right over the native camera area to restore the primary, then right on it to restore the secondary. Right capsule → right can restore another hidden activity, keeping the replaced secondary hidden. Unavailable actions only stretch and return; activities are never stopped.
- Spring enlargement starts from rest and returns with preserved velocity. Repeated events retarget the same spring; a root that becomes secondary stops receiving the previous main pulse. Full-screen position springs again use the selected damping. An occupied main slot no longer delays side-capsule preparation until exact position settling. Only the first island gates fade start on target proximity; arrival is then latched through fade. The extra landing enlargement still requires an existing main island.
- Three profiles: **Stock**, **iOS Reference**, and **Custom**. Custom values are saved separately.
- The main **Duration / Bounce** controls also govern capsule switches after release. Liquid-local duration/bounce controls only tune local deformation. The liquid connection uses a fixed tempo independent of both duration settings; its separate duration slider has been removed. Compact horizontal idle gestures use an analytical rubber spring while held; expanded-card gestures remain native.
- Physical springs configured with duration and bounce. Kotlin math uses analytical damped-oscillator solutions and preserves velocity when retargeted; native geometry uses Xiaomi Folme.
- The expanded card shrinks in width and height during an upward swipe. Content follows the native contour; optional native blur depends on device support.
- Press feedback enlarges the island by 2–8% (4% by default) and springs back on release.
- An experimental liquid connection is restricted to completed capsule merges/splits after touch release and automatic transitions. It stays hidden during dragging and card expansion/collapse. The old saved connection-duration value is ignored. Retraction continues until the contour settles, while native capsule roots remain available.
- Liquid Physics controls neck thickness/reach/curvature, split/merge thresholds, surface tension, viscosity, attraction, recoil, duration/bounce, impact/momentum, content inertia and bounded squash/stretch.
- Polynomial SDF smooth union uses an inverse solve for the actual neck thickness. After formation, a constant-speed thickness governor narrows that cross-section by user request; pressure, radius and local-tip motion retain springs; a separate return spring retracts both tips after pinch-off. Drawing ends only when the residual contour displacement is below 0.03 px and the return spring has settled, rather than at a fixed deadline.
- AGSL is the preferred backend; a cached marching-squares/cubic-Path implementation samples the same field as fallback. Native outline color/width are observed. Scoped native-fill suppression is always restored in `finally`.
- Width/height and content motion use separate native Folme property configurations. The UI preview has been removed again at the user’s request; offline Kotlin-kernel test sequences remain available.
- Secondary capsules have 4 dp of extra spacing, shared by native layout, animation coordinates, and touch regions.
- English and Russian UI, with **System default / Russian / English** in Settings. Android stores the per-app language independently of profiles.
- Diagnostics, report export, theme selection, and a root-based SystemUI restart action.

**Status:** experimental development for the tested HyperOS 4 phone. Build, 86 unit tests, Lint and native-signature/package checks pass. Native surface handoff and AGSL execution have been observed. The user accepted the primary-layout/rim/clearance fixes in 0.6.27. Version 0.6.30 adds hide-all and preserves continuous native card-return movement without a second entrance or reveal wait; The user confirmed card-return and hide-all. In 0.6.32 the returning secondary uses native alpha from the start and passes behind the rounded primary contour via an owned effect on its existing render node; the user confirmed the result. This does not certify every HyperOS template or exact matching of Apple reference videos.

## Next compatibility work

Version 0.6.33 fixes compact merge targeting for activities from the same app (timer and stopwatch), clears a previous card-settling block on a new compact gesture, and binds each bridge to its native pair even when extra hidden roots exist. The user confirmed the bridge in both tested cases: hiding immediately after a card return, and merging timer/stopwatch from the same app. Full queue and gesture compatibility with **three or more concurrent activities** remains experimental; see [compatibility notes](COMPATIBILITY.md).

## Requirements and installation

- HyperOS 4 with the known SystemUI/plugin classes and signatures.
- Modern LSPosed API 102. Legacy Xposed API is not supported or packaged.
- Device testing has used a duchamp phone with `OS4.0.1.0.XNLCNXM`, Android API 37, and LSPosed API 102 / build 7954. Other builds are not automatically considered compatible.

Install `dist/HyperLiquid.apk`, enable HyperLiquid in LSPosed with **SystemUI** scope, and restart SystemUI or reboot. Enable a non-stock profile in the app. Settings refresh through a content observer; island touch also requests a refresh.

Root is needed for the in-app SystemUI restart button. Android briefly recreates the status bar and system navigation after restart.

## Limits

- Full-screen return is experimental and requires Xiaomi’s existing app-to-island handoff. Apps without that native protocol are not supported. The Rust/Flutter launcher itself is not patched. Three transparent effect children blur the backdrop around the flying window, in addition to its content blur and soft shadow. The outside effect blurs what is behind the card; it does not reconstruct app pixels beyond its bounds.
- The expanded card keeps its native vertical position; the camera-level experiment was reverted.
- The liquid renderer currently supports two nearby compact capsules on phones in portrait orientation. It does not invent a missing capsule or keep a native hidden capsule visible.
- Exact reference-video matching, all activity templates, landscape, tablets, and future HyperOS builds are not verified.
- No APK hash allowlist or hash-based blocking is used. Known classes and exact signatures are checked instead; original behavior is retained on unsupported paths.
- No emulator is used. The user checks appearance on a physical phone.

See [compatibility](COMPATIBILITY.md), [test history](TEST_REPORT.md), [reverse-engineering notes](REVERSE_ENGINEERING.md), and [changelog](CHANGELOG.md).

## Build

Use your local Android SDK and a suitable JDK. On the development Windows machine:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat --gradle-user-home D:\HyperLiquid\tools\gradle-home assembleDebug testDebugUnitTest lintDebug
```

Artifacts are copied to `dist/HyperLiquid.apk` and `dist/HyperLiquid-source.zip`. The source ZIP is generated from the current Git commit; vendor APKs, decompiled files, SDK configuration, tools, and signing keys are excluded.

Apple references describe spring behavior and Liquid Glass morphing, not the private Dynamic Island renderer: [Animate with springs](https://developer.apple.com/videos/play/wwdc2023/10158/) and [Applying Liquid Glass to custom views](https://developer.apple.com/documentation/swiftui/applying-liquid-glass-to-custom-views). The liquid model here is an independent approximation. See [frame analysis](REFERENCE_ANALYSIS.md) for measurements and uncertainty.
