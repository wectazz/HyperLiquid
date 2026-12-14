# Changelog

## 1.0.1-beta6

The recorder controls now share translucent circular backgrounds over the native card blur. Enlarged the expanded recording indicator and reduced its compact size.

## 1.0.1-beta5

Use the native stopwatch for compact recording time. Leave the expanded card background to Xiaomi, brighten the controls and show a red recording or amber pause indicator.

## 1.0.1-beta4

Use the native fixed-width digit area for recorder time with a camera-side inset. Give pause and resume the same circular background size as the close action.

## 1.0.1-beta3

Added experimental Xiaomi Screen Recorder controls in the native island and a settings switch. The integration requires the recorder in the LSPosed scope. The native panel handles startup. During recording, the island uses timer action icons, a red indicator and the native highlight color. Pause skips output until the next sync frame after resume.

## 0.6.52

Added automatic and manual GitHub release checks, a persistent pre-release switch and a link to the newest eligible release. Version comparison handles short versions, numeric beta suffixes and stable upgrades.

## 0.6.51

iOS Reference now uses the captured Custom motion settings, including the spring, shared enlargement, arrival controls and all 17 liquid sliders. Selecting a fixed profile now writes its own liquid values.

## 0.6.50

Recheck the native primary capsule bounds after each fullscreen return to an occupied island, even when the same two activities remain visible.

## 0.6.49

Restore the 0.6.45 split timing and viscosity/tension response while retaining the 1.20 thickness maximum.

## 0.6.48

Raise the maximum bridge thickness from 0.80 to 1.20. The default remains 0.48.

## 0.6.47

Keep the expanded card centered and visible during an upward drag. Limit held shrink and blur to 30% of the former range. Xiaomi handles completion and cancellation.

## 0.6.46

Shorten the connected narrowing phase from 180 to 100 ms at nominal settings. Bound it to 80–120 ms while preserving linear narrowing, detached tip retraction and native capsule motion.

## 0.6.45

Island expansion now ranges from 2% to 12% and controls presses, first appearances, fullscreen landings, merges and splits. Existing preferences are preserved.

## 0.6.44

- Swipe a lone capsule either way to hide it. A right swipe still restores a hidden secondary when one exists.
- Fade the last manually hidden capsule over the final 6 dp of travel toward the camera.
- Add a first capsule speed control under Gestures. The default retains the 0.6.43 response.

## 0.6.43 - 13 December 2026

- Reduce adaptive and monochrome glyph width from 64 to 48 dp in all five densities. Legacy artwork retains its original margins.
- Adjust only the first fullscreen arrival into an empty island. The native capsule opens a little more slowly and rebounds further. Window flight, side arrival, bridge and card timing stay unchanged.

## 0.6.42 - 13 December 2026

- Begin the first native capsule at window arrival and expand its contents and background together with a spring. Hold the window fade until compact drawing starts, with a 100 ms fallback.
- Invalidate remembered primary owners on Hidden, Deleted and Empty transitions. Preserve the existing occupied-slot timing and bridge behavior.

Historical iterations are consolidated below. Detailed prior investigation notes remain in Git history; superseded experiments are not current behavior.

## 0.6.41 - 13 December 2026

- Restore the standard Miuix bloom rim on both top GlassIconButtons. Inherit the top-bar material and use theme-aware GlassDefaults.style lighting. Settings panels/dialogs remain borderless.
- Debug code 96 built, installed and opened on the physical phone. The user accepted the result.

## 0.6.40 - 13 December 2026

- Add a top SystemUI restart action beside diagnostics, reusing root execution and confirmation. Both controls use GlassIconButton.
- Four pages now use HorizontalPager: content swipes track the finger, while bottom-bar selection animates the page. Preserve independent scroll states and record the moving pager only once for glass sampling.
- Read the displayed app version from PackageManager instead of a stale literal.
- Release APK asset name is always HyperLiquid.apk. Documentation is English; English/Russian app localization remains available.
- Source pushes use [skip ci]. Do not start remote builds without a user request.

## 0.6.39 - 13 December 2026

- Add the supplied launcher artwork in density-specific drawable resources, adaptive/round and monochrome variants, plus a reproducible resize script.
- Configure production Release signing from environment variables, with failure when required signing inputs are absent. Local builds remain Debug.
- Add build/release Actions: optional version, version code and Pre-release input. Empty version builds an artifact without publishing.
- Accept versions 1, 1.0, 1.0.0 and beta suffixes. Friendly input errors replace tracebacks.
- Use the existing :app:testDebugUnitTest task alongside :app:assembleRelease and :app:lintRelease; this AGP configuration has no testReleaseUnitTest task. CI produces only a signed Release APK.
- Enable Gradle Build Cache, parallel execution and Kotlin incremental compilation. setup-gradle persists Gradle User Home. Configuration cache remains disabled.
- Production CI run 49042850627 passed, signed and published v1. The user deleted that test release/tag and explicitly requested no republication.

## 0.6.38 and recent bridge iterations - 13 December 2026

| Version | Change and outcome |
| --- | --- |
| 0.6.38 | Manual merge minimum age 12 ms, proximity bounded by mergeThreshold + 0.08 and length. Connected response 0.18 s; detached tip response 0.14 s. The user ended tuning despite a remaining split concern. |
| 0.6.37 | Remove forced joined state at begin; require post-release proximity. Retarget final detached tips slightly inside native fill with velocity preserved. |
| 0.6.36 | Revert special early mergeFormation experiment. Invert SDF smoothing from actual endpoint reach; remove duplicate detached handoff multiplication. |
| 0.6.35 | Try a separate smooth formation spring and faster pinch-off. Superseded after phone feedback. |
| 0.6.34 | Increase extra native spacing from 2 to 4 dp. Carry commit elapsed time into the first frame; continue signed narrowing below pinch-off. |
| 0.6.33 | Compare native content View identities rather than package names for timer/stopwatch. Pin the participating pair despite extra Hidden roots. User confirmed both tested 3-activity missing-bridge scenarios; broader compatibility is not certified. |

## Compact capsule flow - 12 December 2026

| Version | Change and outcome |
| --- | --- |
| 0.6.32 | Small emerges below Main with native alpha and an owned rounded overlap mask on the original BackgroundView. Remove owned Z/mask after overlap or role change. User accepted. |
| 0.6.31 | Remove additional reveal waits from all Small paths. User accepted earlier visibility but requested underlap, delivered in 0.6.32. |
| 0.6.30 | Ordinary expanded-card return uses continuous native Big-to-Small slide, without Arrival/bridge/reveal wait. User confirmed this and hide-all. |
| 0.6.28-0.6.29 | Main-left hides the last visible activity when the secondary is already Hidden. Intermediate reveal/card-settling experiments exposed cover overlap and were superseded. |
| 0.6.27 | Synchronize native Big layout with clip on Small-role changes; bound right rubber by neighbor gap; normalize the union field and inset the native rim. User confirmed all three fixes. |
| 0.6.26 | Signed velocity-preserving rubber and constant-speed analytic connected-width governor. Initial visual result was rejected; rim/layout correction followed. |
| 0.6.25 | Restore hidden secondary by primary-right swipe using native content/gesture state. User confirmed restoration. |
| 0.6.22-0.6.24 | Gesture-routing experiments; the latest primary-right restoration rule supersedes earlier primary-left restore behavior. |
| 0.6.20-0.6.21 | Configurable earlier side arrival. |
| 0.6.16-0.6.19 | Iterate capsule movement, masking, native alpha and arrival timing; later native-alpha/underlap flow supersedes temporary reveals. |
| 0.6.13-0.6.15 | Fix private native-state access; route all fullscreen returns to the right when Main is occupied. Refine whole-circle Hidden motion and transition clipping. |
| 0.6.12 | Start primary growth from rest instead of a summed velocity kick; stop pulses when a root becomes secondary. |
| 0.6.10-0.6.11 | Native Hidden gestures, stronger bounded landing pulse and exterior backdrop blur. Reduce overly strong exterior blur after user feedback. |
| 0.6.0-0.6.9 | Hook the existing SystemUI/launcher surface handoff: uniform shrinking with physical center/log-scale springs, lifecycle cleanup, content blur and automatic secondary arrival. No Rust launcher patch. Early flashing and slot selection required later fixes. |

## Earlier bridge and physics work - 10-11 December 2026

- 0.5.18: fixed bridge tempo independent of both duration controls; remove the separate duration slider and ignore its saved value. Subsequent 0.5.19-0.6.x work retained this policy.
- 0.5.5-0.5.17: investigate native duration, missing bridge, neck holding, outline and endpoint behavior. These are experimental steps, not individual claims of visual acceptance. 0.5.6 restored bridge synchronization with native timing; later fixed-tempo policy superseded that dependency.
- 0.5.4: continuous detached-tip retraction without the observed freeze, confirmed by the user. 0.5.2-0.5.3 endpoint experiments were superseded.
- 0.5.0-0.5.1: SDF liquid bridge and physical morphing in the original window; remove the temporary UI preview again on request.
- 0.4.14-0.4.21: temporary connection between native capsules, native outline sampling, trigger diagnostics and merge/split gates. Early drag-driven triggers were later removed; current bridges run after release or automatically.
- 0.4.13: slight enlargement on hold and restrained music-circle rebound, accepted by the user. Earlier compression and overly strong small-circle spring were replaced.
- 0.4.9: keep content and contour synchronized after expanded timer collapse; user confirmed. Earlier 0.4.7-0.4.8 tracking was insufficient.
- 0.4.6: revert camera-level expanded-card positioning. 0.4.5 fixed transparency/black flash, confirmed by the user; 0.4.1-0.4.4 placement/content experiments were superseded.
- 0.4.0: retain only Stock, iOS Reference and Custom; use analytic springs preserving velocity on retargeting. Keep separately saved custom settings.
- 0.3.0-0.3.1: native state/transition hooks and corrected damping/mass mapping. User confirmed Snappy/Silky speed differences after reselecting profiles; these profiles were later replaced by the three-profile structure.
- 0.2.1-0.2.4: root restart, modern plugin-loader discovery, native rendering and diagnostic counters. Remove APK hash blocking by explicit request. Runtime logs after LSPosed recovery confirmed loaded hooks, rather than proving every effect visually.
- 0.1.0-0.2.0: initial Modern LibXposed module, Compose settings, analytic spring math, native collapse geometry, reports and export. Early compilation/math checks were not HyperOS runtime verification.
