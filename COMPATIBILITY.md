# Compatibility and known limits

## Xiaomi Screen Recorder

The experimental adapter targets LION-4.16.2.3.1 (41602031). It relies on Xiaomi's switch window and the HyperOS 4 island plugin. Other recorder versions, landscape and multiple simultaneous activities need separate validation.

## 0.6.47

Centered upward drag applies when card narrowing is enabled and valid expanded and compact geometry is available. Unsupported paths keep native handling.

## 0.6.45

Shared expansion applies to supported native compact transitions. Actual visible growth depends on the native bounds and available space.

## 0.6.44

The last-capsule fade uses the phone's native cutout coordinates. Missing coordinate access falls back to native visibility. The new swipe actions share the compact gesture path, which requires window return enabled.

## 0.6.43

The revised spring uses the existing first-capsule path. It requires a matching fullscreen return and a single visible BigIsland. Launcher masks and icon caches can affect the displayed size.

## 0.6.42 first capsule

The new transition targets portrait fullscreen returns to an empty island, including a timer after media inactivity. Device confirmation of that sequence is pending. The 0.6.38 bridge timing is unchanged.

## Supported environment

- HyperOS 4 only, with the known SystemUI/plugin classes and exact signatures.
- Modern LSPosed API 102; tested with build 7954. Legacy API is unsupported and not packaged.
- Physical testing used a duchamp phone, OS4.0.1.0.XNLCNXM, Android API 37.
- Compact liquid rendering targets nearby native capsules on a phone in portrait orientation. Landscape/tablets/other templates are not certified.
- No runtime APK hash allowlist or hash-based blocking. Unsupported paths keep native behavior.

## Current retained behavior

Version 0.6.39 changes the launcher icon and build/release infrastructure. Animations remain at 0.6.38. The user chose to keep that version after reporting a remaining split-animation issue; that issue is not claimed to be fixed.

The extra native gap is +4 dp. A released manual merge joins when age >=12 ms and normalized gap <=min(mergeThreshold+0.08,length). The connected bridge uses a 0.18 s base response in 0.6.49; detached tip retraction uses 0.14 s. These change the bridge rather than the native capsule movement. General/local duration controls do not govern bridge tempo.

Connected width narrows at constant speed. After pinch-off, an analytic spring controls actual detached endpoint reach through inverse SDF. No second handoff multiplier is applied to detached smoothing. In the last 20%, the spring targets slightly inside the native fill (-0.08), preserving velocity, to avoid waiting asymptotically on the edge. A saddle cap prevents a new connection during recoil.

## Native slots and gestures

| Gesture/state | Result |
| --- | --- |
| Right capsule left | Hide secondary in native Hidden; keep main/activity running |
| Main right with a free right slot | Restore a hidden activity to secondary |
| Main left when Small is empty and Hidden exists | Hide the last visible main too |
| Right over default-camera area with no main | Restore a main, then primary-right can restore secondary |
| Right capsule right with another Hidden activity | Restore it; keep the replaced secondary hidden |
| Unsupported/unavailable compact action | Bounded rubber without stopping activities |

A returning fullscreen activity uses the existing right slot when the main slot is occupied. No secondary-to-main fullscreen exception remains. Ordinary expanded-card return is different: the previous compact main moves right through native Big-to-Small animation without an extra bridge, side-entry or reveal wait.

## Device-confirmed fixes

| Version | Confirmed scope |
| --- | --- |
| 0.6.27 | Primary left background matches content, capsules do not touch under right rubber, no false residual rim bridge |
| 0.6.30 | Continuous ordinary card return and hiding both visible activities |
| 0.6.31 | Early secondary visibility from the beginning of movement, but layering still needed correction |
| 0.6.32 | Secondary emerges beneath rounded Main without covering its text; native alpha preserved |
| 0.6.33 | Bridge after a previous card and between timer/stopwatch from the same package |
| 0.6.34-0.6.38 | Iterative bridge timing/shape changes; do not infer acceptance of every visual endpoint. The user stopped tuning at 0.6.38 |

Three activities (music, timer, stopwatch) were observed with two visible slots and native Hidden queue. Scene rendering now pins specific content identities rather than requiring exactly two eligible native roots. This fixes the tested missing connection, but does not certify every 3+ queue order, automatic transition, app handoff or simultaneous visible layout.

## Underlap and native card flow

The returning Small root uses native alpha immediately, Z below Main, and an owned rounded RuntimeShader effect on its original BackgroundView only while overlapping. The effect maps render-node coordinates to window coordinates and masks Small inside Main's current rounded bounds. No new View/window is added. Only the owned mask/Z is removed on exit, role change, configuration off or error.

Ordinary expanded-card return uses the accepted native slide without this extra mask. Card blocking tracks live Big/Small animators and appearance baselines; stale Hidden delegates cannot hold it forever. A new explicit compact commit can interrupt the previous card's settling tail without enabling a bridge during ordinary card expansion/collapse.

## Fullscreen return and blur

This experimental feature requires Xiaomi's existing app-to-island handoff. Unsupported apps/protocols are not added by inference. The Rust/Flutter launcher itself is not patched and no separate native/kernel module is installed.

The actual app surface shrinks uniformly with analytic position/scale springs and preserved incoming velocity. Content blur and three exterior effect children plus a soft shadow are removed at handoff. Current exterior reach/radius is 56 screen pixels. Exterior blur samples backdrop around the card; it does not reconstruct app pixels beyond its bounds. No global SurfaceFlinger/blur setting is changed.

Only first-island landing gates fade on target proximity. An occupied main slot allows earlier secondary preparation and bounded primary growth; the side-arrival timing control applies to this native fullscreen path, not every notification. Repeated impact retargets the same spring; a root promoted to Small stops receiving the previous main pulse.

## UI, signing and operational limits

- Compose Miuix Glass 0.9.5-rc05; no UI preview and no emulator-based approval.
- Expanded cards retain Xiaomi's native vertical placement. The camera-height experiment was explicitly reverted.
- Text/content move with the island; no inverse child compensation.
- Device blur depends on the native rendering path and support.
- Local APKs are Debug; GitHub artifacts are signed Release. A new signing certificate cannot update an installed Debug certificate; see docs/RELEASING.md.
- Build/test success does not prove runtime injection or exact video matching.
- Other HyperOS versions, privacy/call/charging templates, landscape, tablets, crash recovery and future builds need their own evidence.
- No complete FPS/Perfetto, GPU, thermal or long-duration stability measurements are available. Mathematical 60/90/120/144 Hz tests are not physical refresh-rate certification.

Detailed per-iteration traces remain in Git history. These notes consolidate current behavior and meaningful acceptance boundaries instead of carrying obsolete experiments as current requirements.
