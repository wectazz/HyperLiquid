<h1 align="center">HyperLiquid</h1>

<p align="center">
  <img src="artwork/banner.png" alt="HyperLiquid Beta by wectazz" width="100%">
</p>

HyperLiquid is an LSPosed module that customizes how Xiaomi's built-in HyperIsland moves on **HyperOS 4**. It adds spring animations, a liquid connection between capsules, and swipe gestures for hiding and restoring live activities.

Start a timer while music is playing, then swipe Home from Clock. On supported devices, the Clock window shrinks and blurs as it reaches the island. Music stays in the main capsule, and the timer slides out on the right. If the island is empty, the timer expands into the main capsule with a small bounce.

## What you can customize

- **Motion** — Adjust how quickly the island expands, how far it bounces, and how much it grows on press, appearance, window landing, merge and split. The shared expansion setting ranges from 2% to 12%.
- **Liquid transitions** — Tune the shape and stretch of the connection between two capsules. It appears when they merge or separate after a swipe or an automatic change.
- **Window return** — Adjust blur, how fast the first capsule opens, and how early the second capsule appears when you swipe Home from a supported app.
- **Expanded cards** — Drag up to shrink the card slightly in place. Release to complete the swipe into the island.

Choose **Stock** for Xiaomi's default behavior, **iOS Reference** for a preset inspired by iOS animations, or **Custom** to tune the effects yourself. HyperLiquid saves your custom settings separately.

> [!WARNING]
> This is an experimental release. Some visual glitches may occur, especially with three or more simultaneous activities.

## Gestures

Hiding a capsule keeps its activity running. You can tuck away a timer without stopping the countdown.

| Gesture | Result |
| --- | --- |
| Swipe either way when there is only one activity | Hide it without stopping it. |
| Swipe left on the right capsule | Hide the secondary activity. |
| Swipe right on the main capsule | Bring a hidden activity back on the right. |
| Swipe left on the main capsule while the secondary is hidden | Hide the remaining capsule. |
| Swipe right over the camera area when both are hidden | Restore the main capsule. Swipe right again to bring back the second one. |

## Getting started

1. Install `HyperLiquid.apk` on a HyperOS 4 phone with LSPosed API 102.
2. Enable HyperLiquid in LSPosed and select **SystemUI** as its scope.
3. Restart SystemUI or reboot the phone.
4. Open HyperLiquid, enable the module, and choose **iOS Reference** or **Custom**.

Most settings apply without a restart. If the island still looks unchanged, open **Diagnostics** to check whether the hooks loaded. The in-app SystemUI restart button requires root.

## Screen Recorder (experimental)

For Xiaomi Screen Recorder, also select **Screen Recorder** (`com.miui.screenrecorder`) in the HyperLiquid LSPosed scope and restart both processes. Turn on **Settings → Screen recording in HyperIsland** with the module enabled. Start recording with the usual Xiaomi controls. The capsule appears only during recording. Expand it to pause or resume file output. The cross stops and saves the recording.

**Pause keeps screen and audio capture running.** The module skips samples in the output file and waits for a new video keyframe on resume. Stop recording before displaying sensitive content. The original floating controls return if the island is unavailable.

## Updates

HyperLiquid checks public GitHub releases when you open the app. You can also use **Settings → Updates → Check for updates**. Enable **Include pre-releases** to see beta builds. The update dialog opens the selected release page on GitHub so you can review the changes and download the APK yourself.

## Compatibility

HyperLiquid works inside Xiaomi's SystemUI and uses its existing activities. Window return requires an app that already supports minimizing into HyperIsland. The liquid effect supports two nearby capsules in portrait mode. Handling three or more simultaneous activities is experimental.

Tested on `duchamp` running `OS4.0.1.0.XNLCNXM` with Android API 37 and LSPosed build 7954. Other firmware builds may differ.

[Compatibility](COMPATIBILITY.md) · [Changelog](CHANGELOG.md) · [Build and signing](docs/RELEASING.md) · [Test report](TEST_REPORT.md)
