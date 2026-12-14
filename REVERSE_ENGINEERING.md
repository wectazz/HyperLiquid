# Reverse-engineering and native integration notes

DeskClock supplies `sameWidthDigitInfo.timerInfo` with timer type 1 for a running stopwatch and 2 for pause. The recorder converts elapsed time into the corresponding wall-clock base at each state change. The plugin measures and ticks the compact chronometer. Its expanded container applies the system background material or an opaque fallback.

## Screen Recorder

RecorderService notification 110 opens settings. The native switch window in the inspected build is `j0.i`. Its status 2 starts the elapsed-realtime chronometer and hides the idle actions. The same switch controls start and stop. The recorder handles file browsing, settings and close through separate controls.

The recorder sends a package-targeted session handle to SystemUI. SystemUI checks the sender and supplies compact templates and expanded views to DynamicIslandContent. The recorder validates the sender UID on replies. A local timeout restores the floating controls if acknowledgments stop. Audio and video buffers remain inside the recorder process.

The adapter publishes the active window only in state 2. DeskClock uses action_pause_timer, action_restart_timer and action_close. The plugin maps these names to selectors in ModuleButtonViewHolder. The stock button container was blank on the test device, so the recorder card binds the same resources to individual 52 dp targets.

The recorder has no native pause action in the inspected build. A recorder-local MediaMuxer hook skips samples during pause and offsets timestamps on resume. Audio and video share a cut boundary at the next video keyframe. Capture and encoding continue while paused.

## 0.6.50

On 0.6.49, two consecutive Clock returns reused the same music and timer views. The first refresh moved the primary right edge from 777 to 754 px, leaving 24 px before the timer at 778 px. The next return started at 777 px and skipped the refresh. AppExpanded can hide the intermediate solo layout from the compact role cache.

The compact pair now includes an occupied landing counter independent of the impact spring. A new landing checks the native target and content width again. Only a mismatch invokes bigIslandChangedAnimation. A delayed layoutSync sample reports the transformed gap in window coordinates.

## 0.6.47

During swipeUpExpandedAnimation, the target retains the expanded container translation and center. Each opposing clip edge travels half the requested size reduction. Expanded alpha stays at one. Native gesture recognition and the released transition remain in place.

## 0.6.45

First entry derives damping from the requested overshoot and starting width. The damped frequency depends on first capsule speed. Other impact pulses retarget from rest and preserve velocity. The bridge drawing toggle no longer gates compact impact feedback.

## 0.6.44 last capsule

On phones, bigIslandToHiddenAnimation uses a cutout target with independent CONTAINER_ALPHA timing. For a manual last-slot hide, sample the native clip plus translation after updateContainer and compare all four edges with the delegate's cutout coordinates. Fade over the last 6 dp and keep opacity monotone through recoil. Leaving Hidden clears tracking. Small-to-Hidden merges retain their original path.

## First capsule spring in 0.6.43

The draw pass uses a 0.30 s response and 0.39 bounce. Only the single matching primary enters this path. The earlier visibility handshake and the window surface motion are unchanged.

## First capsule handoff in 0.6.42

The recording showed an empty camera area around 3.60 s and a full timer by 3.64 s. The previous first-slot path requested close_app_end below 15% window opacity. It now requests the compact view when the shrinking surface reaches the target. A matching single visible BigIsland acknowledges dispatchDraw. The native draw pass expands around its center with a 0.26 s response and 0.34 bounce. The canvas transform is restored in finally. Fade waits at most 100 ms for drawing. Hidden, Deleted and Empty state changes invalidate cached return owners by view identity.

## Scope and evidence

The implementation modifies Xiaomi's native HyperIsland in SystemUI using Modern LibXposed API 102. Vendor APKs/decompiled sources remain under ignored analysis/ and are never committed. JADX 1.5.7, DEX-table inspection, aapt2 36.0.0 and local frame analysis were used. Some unrelated plugin methods failed decompilation; that is not successful analysis of the entire APK.

No APK is modified on disk and no runtime hash allowlist is used. Identity checksums in offline reports describe inputs/artifacts only. Hook installation uses known classes and exact signatures, with original behavior on unsupported paths. Build/static checks are separate from physical-device observations.

Recent changes build on the 0.6.38 implementation. Version 0.6.39 adds artwork, Gradle signing/version properties and GitHub automation, without changing native hooks. Detailed experimental traces remain in Git history; current notes consolidate the contracts needed to maintain the implementation.

## Component boundary and loader

SystemUI owns com.android.systemui.plugins.miui.dynamicisland.DynamicIslandContent and NotificationDynamicIslandPlugin. The latter uses action com.android.systemui.action.PLUGIN_MIUI_DYNAMIC_ISLAND, version 1. Actual island drawing/controllers live in MIUISystemUIPlugin.apk.

The loader observation point is:

```text
com.android.systemui.statusbar.notification.DynamicIslandPluginController
void onPluginLoaded(com.android.systemui.plugins.Plugin,
                    android.content.Context,
                    com.android.systemui.plugins.PluginLifecycleManager)
```

The native method casts to NotificationDynamicIslandPlugin, creates its holder and obtains getDynamicIslandContent(). The observer is installed synchronously; visual hooks are installed on a worker using the plugin Context's classloader. The hash gate was removed at the user's request in 0.2.2. Existing native instances are handled on subsequent method calls.

## Native hierarchy, bounds and drawing

DynamicIslandBackgroundView extends FrameLayout and contains DynamicIslandContentView. Content roots remain Xiaomi-owned. Background drawing, content and native business logic must not be duplicated as an overlay.

```text
miui.systemui.dynamicisland.DynamicIslandBackgroundView
void onDraw(android.graphics.Canvas)
getActualLeft(), getActualTop(), getActualWidth(), getActualHeight()
setActualLeft(int), setActualTop(int), setActualWidth(int), setActualHeight(int)
getDrawable(), getStokeWidth(), alphaAnimation(float)
```

Despite their names, ActualWidth and ActualHeight are right/bottom coordinates. Native onDraw uses drawable bounds (actualLeft-stroke, actualTop-stroke, actualWidth+stroke, actualHeight+stroke). Geometry uses that convention and the root's current matrix/position. Native backgroundAlpha remains authoritative; Folme updates it through the original scheduling path.

A valid compact scene replaces only the selected pair's container GradientDrawable fills and internal native outline for the owned pass. The renderer draws before children in DynamicIslandWindowView.dispatchDraw. All suppressed alpha/drawing state is restored in finally, including on exceptions. Camera geometry is restricted to the native-covered cutout region, not an added decorative bubble.

## Spring model and native properties

The user's duration/bounce mapping is:

```text
mass = 1
stiffness = (2*pi/duration)^2
dampingCoefficient = 4*pi*(1-bounce)/duration
acceleration = (-stiffness*(position-target) - dampingCoefficient*velocity)/mass
```

Kotlin Spring solves underdamped, critically damped and overdamped oscillators analytically. Configure/retarget preserve x and velocity; impulses add momentum. Duration is a response parameter rather than a hard stop. These formulas are a selected approximation, not a claim of bitwise identity with Apple's private implementations.

Config.damping is a dimensionless ratio, not the coefficient above. In Folme's observed implementation, passing user mass both through response and native mass incorrectly scaled exponential decay. Native factors therefore use [dampingRatio, 2*pi*sqrt(mass/stiffness), 1]. Tests compare them with the independent oscillator over multiple masses.

Native transition contracts include:

```text
IslandAnimProperties.toAnimState(boolean): AnimState
IslandTransitionExecutor.execute(AnimState, AnimConfig, AnimState, boolean,
                                Function0, Function1, Function1, Function1,
                                Function2, boolean): void
AnimConfig.copy()
AnimConfig.setSpecial(FloatProperty, AnimSpecialConfig)
```

Changing only active swipe targets did not affect reset/completion animations. NativeSpringHooks therefore adapts geometry property-specific ease in state construction and executor configs. Original callbacks, noAnim paths, alpha/blur/color behavior are preserved unless the specific collapse adapter owns them. AnimConfig.copy is shallow for special entries: changed entries are copied individually, retaining flags, delay, fromSpeed, startImmediately, minDuration, tintMode, tag and safe-value bounds. No global Folme/View hook is added.

Collapse detection uses expanded alpha and native target geometry. Width/height shrink uniformly where supported; clip boundaries retain Xiaomi targets and physical springs. A bounded portion of native gesture velocity creates asymmetric geometric impulses. This is not a measured physical transfer function from Apple's renderer.

## Fixed-tempo bridge and visible geometry

LiquidPair owns one committed native pair, not an independent activity hierarchy. The user allows release/automatic bridges only. Touch down cancels/suppresses the connection; normal holding and card expansion/collapse must not arm a new scene.

The connected neck uses the narrowest SDF cross-section, not a midpoint pressure guess. An inverse solve maps desired width to polynomial smooth-min pressure k. Since 0.6.26, width follows an exact constant-speed governor after formation. Pressure, radii, local tips and capsule motion retain springs. The obsolete bridgeDuration value and both duration controls do not govern the production bridge tempo.

Bridge timing in 0.6.49

- Extra native space: +4 dp, shared by layout/animation targets/hit regions.
- Manual merge: no forced joined state at begin; age >=12 ms and gap <=min(mergeThreshold+0.08,length), then ordinary formation pressure. The special rapid/mergeFormation experiments were cancelled.
- Connected NECK_RESPONSE is 0.18 s. The interval is 0.18 × (0.8 + 0.3 × viscosity) / sqrt(tension), as in 0.6.45.
- Detached tipRetraction base response: 0.14 s, adjusted by the fixed local viscosity/tension expression. In the last 20%, target becomes -0.08 inside the original fill, preserving velocity.

Early pressure-only experiments produced plateaus or abrupt visual collapse despite numerical progress. In PID21239, a live scene's pressure fell approximately 67 to 11 in 66 ms after pinch-off. Signed pressure continuation was also multiplied by the handoff spring, accelerating visible collapse. A separate uninterrupted split completed without a new touch, so not every abrupt end was touch cancellation.

Detached smoothing now solves for visible endpoint reach. Find the facing zero-contour endpoints of the independent bodies at their shared horizontal section. Requested tip points lie at remaining/2 of their gap. At each point, required k=da+db+2*sqrt(da*db); use the smaller result and cap below the current saddle. This directly controls external geometry. Do not multiply this detached k by handoff again. Handoff restores body deformation and native drawing. When external reach has crossed into the native fill, removing its remaining influence does not cut off a visible tip.

The no-rejoin cap survives native gap recoil. Rendering finishes after contour residual and handoff velocity settle rather than an arbitrary deadline. The user still reported a split concern and then explicitly chose to leave 0.6.38; do not describe it as fully corrected.

## Rendering and outline

AGSL is preferred; a cached marching-squares/cubic-Path implementation samples the same field as fallback. Native outline color/width are observed. Near the zero contour, field values are normalized by a finite-difference gradient before antialiasing. The outline is inset into the normalized contour; fallback clips its stroke inside the path. This avoids a false rim neck after mathematical separation.

Geometry and content use the same native root. Older inverse child scaling/translation compensation caused text desynchronization and must not return. Side covers are not clipped with a permanent vertical reveal edge.

## Slots, explicit hide and three active activities

Native StateHandler/Big/Small/Hidden handlers and their existing activity lists remain authoritative. SecondarySwipeHooks intercepts only supported compact horizontal gestures, suppressing the native preview's whole-queue rotation while retaining native expanded gestures.

Secondary-left sets user-hidden/merging ownership before native Hidden.handleReplacedState, clears Small and retains Main. The activity continues running. getHiddenAnimState keeps full Small geometry/alpha while moving toward an absorption center within Main. UpdateContainer clips/attenuates only the covered content and hides the owned root after full horizontal absorption; role changes restore owned state. Main-right restores native Hidden into a free Small slot. Main-left can hide the last visible Main after Small is hidden. Default-camera right restores Main; unavailable actions rubber.

Compact merge target identity is a content View, not package name: timer and stopwatch can share the Clock package. The package filter remains separate for fullscreen protocol ownership.

The December 13 three-activity clip contained music, timer and stopwatch, with two visible slots and a native Hidden queue. In 0.6.32, one post-card hide lacked scene begin; a timer/stopwatch hide also lacked merge target due to package comparison. The renderer additionally required candidates.size==2, allowing a third retiring/Hidden root to suppress the bridge.

Version 0.6.33 pins main/participant content identities selected from committed before/after topology and outgoing merging identity. Only those two fills are suppressed; other roots continue native drawing. A new explicit compact commit can end the previous card's settling block, but does not itself permit a bridge during an expanded card. In PID14293 all 15 observed secondary hides obtained both native merge target and split=false scene begin; five commits interrupted a previous card tail. The user confirmed both targeted cases. Full 3+ behavior is not certified.

## Native layout, side arrival and underlap

On a Small-role change, synchronize native Big layout with its clip using the original bigIslandChangedAnimation, outside touch/expanded/fullscreen handoff. Defer while landing is pending and only refresh a genuine layout mismatch. This fixed the short left background/cover alignment in 0.6.27.

Right rubber is bounded by the current neighbor clearance and keeps its sign through release. Main growth starts from rest and stops on a root that becomes secondary. It does not sum initial velocity kicks into a size jump.

Ordinary expanded-card return keeps native Big-to-Small rightward movement. Wait for live Big/Small animations, excluding stale Hidden animation flags, and update appearance baselines. Do not start a second Arrival/bridge/reveal cycle. The user confirmed this flow and hide-all in 0.6.30.

Extra alpha reveal was removed in 0.6.31. Since 0.6.32, an arriving/restored Small uses native alpha immediately, lower Z and a rounded owned underlap effect on the original BackgroundView only during overlap. The shader maps its local coordinates through the current matrix/offset to Main's rounded signed-distance contour. Z alone was insufficient because active SDF suppresses Main's original fill. The owned effect/Z is cleaned up on exit, role change, configuration off and failure. Ordinary card-return is excluded. The known BackgroundView has no competing RenderEffect in the inspected source. The user confirmed this layering.

## Fullscreen return and launcher boundary

The inspected MiuiHome RELEASE-8.01.02.9258 (code801029258) has no DEX; libapp_launcher.so is Rust and libapp.so is Dart AOT. Internal WindowTransitionAgent/SfAnimAgent symbols in .gnu_debugdata did not establish a safe ABI. No launcher binary or separate native/kernel module is patched.

Later investigation found Xiaomi's SystemUI-side app-to-island protocol. FullscreenReturnHooks transforms the real appSc surface with analytic uniform scale/position springs and preserves incoming geometry velocity. No screenshot/overlay window stands in for the app. Existing element/host visibility is controlled at handoff to avoid full-screen flashes. Content blur and transparent exterior effect children are owned only during flight and removed on completion/interruption. Exterior backdrop blur is not reconstructed app-image pixels outside the crop; a soft shadow is also present. Current reach/radius is 56 screen pixels.

An occupied main is retained, and any returning fullscreen activity uses the right slot. The former promotion exception for apps opened from secondary was cancelled. Ordinary island-card expansion can still promote through its native path. sideArrivalAdvance controls preparation timing for the occupied-main fullscreen path. Only the first island gates fade on position proximity; landing is latched so fade does not restart. Main receives a bounded spring growth on impact.

The user confirmed the absence of the large fullscreen flash after the relevant fixes, but exact app/template matching and all exterior blur appearances remain device-dependent. Do not infer universal app support from the Rust launcher or one accepted timer/music sequence.

## Research and operational limitations

- Plugin classloader installation, reflection signatures, DEX packaging, actual runtime counters and physical appearance are different evidence levels.
- LSPosed logs rotate at roughly 4 MiB. Select the current modules log and current SystemUI PID; a stale file can falsely suggest no hooks executed.
- Settings live in the app's credential-encrypted shared_prefs/settings.xml, not an assumed user_de copy. Preserve user preferences during updates.
- Modern metadata, entry class and compileOnly API packaging are checked by scripts/verify_apks.py.
- No emulator is used for current verification. An old 0.1.1 AOSP UI check is historical and does not validate current Glass UI or HyperOS injection.
- No comprehensive GPU/frame-time/thermal/long-running stability or every template/refresh-rate certification is available.
