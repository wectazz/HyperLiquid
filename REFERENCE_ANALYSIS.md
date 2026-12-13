# Analysis of three motion references

## Source data and reproducibility

Only source frames were used. scripts/analyze_references.py records FFprobe presentation timestamps, frame numbers and full-resolution PNGs; FFmpeg select does not synthesize intermediate frames. Local results are under ignored tools/video-reference/liquid-three/native/. Videos and generated frames are not committed.

| Reference | Dimensions | Total frames | Inspected intervals, seconds | Extracted frames |
| --- | --- | ---: | --- | ---: |
| 59ed561... | 720 x 1280 | 231 | 5.625-7.4375; 7.750-8.750 | 63 |
| e4c9f4... | 1138 x 1080 | 547 | 0-1.2; 6.25-7.4333; 12.2167-13.55; 14.2167-15.4833 | 151 |
| TikTok_7711462746998492434 | 720 x 1280 | 496 | 0.7-1.7; 8.8667-11.3333 | 106 |

A total of 320 frames were extracted. The maximum source-frame intervals were 62.5, 66.7 and 33.3 ms respectively, limiting pinch-off timing precision.

## Visible phases

In the first clip's stopwatch split, an attached protrusion is visible at 8.3125 s, a neck around 8.354 s and separated contours by 8.4167 s. Residual motion continues approximately to 8.58-8.75 s. A neck does not appear retrospectively between stationary bodies.

In the second clip, the initial capsule contracts at 6.433-6.567 s, becomes a shared silhouette at 6.600-6.733 s and separates from 6.767 s. The neck lasts approximately 0.13 s; the broader transition and recoil last around 0.8 s. Content changes placement/visibility inside the shell without following every local edge deformation.

The right gap grows from about 0.22 to 0.48 capsule heights, then returns to about 0.12-0.16 heights without reconnecting. Distance alone is insufficient: the model needs memory of pinch-off.

In the third clip, merge is visible around 0.833-0.967 s, settling around 1.17-1.3 s; another split begins around 1.4-1.567 s and completes around 1.6-1.7 s. Physical camera apertures and light reflections are not liquid geometry and must not be deformed.

The second clip contains three activities. This is a visual reference, not evidence that Xiaomi's controller supports three simultaneous visible slots.

## Camera registration and uncertainty

scripts/measure_reference_geometry.py estimates a homography using ORB screen features outside the island/titles, RANSAC and weak-match rejection. It accepted 12/19, 29/36 and 18/31 camera poses. Remaining frames can be viewed but do not support precise size comparisons. Registered geometry and multiple brightness-threshold measurements are stored as CSV; original PNGs remain unchanged.

Homography compensates planar screen motion, not glare, compression, exposure or finger occlusion. Combined width includes secondary droplets; it is not the primary activity width. A gap of 0.48 heights is not bounce=0.48. Adjacent-frame pixel derivatives are too segmentation-sensitive to present as exact Apple velocities.

## Model requirements and initial calibration

- Separate geometry, neck and residual-deformation springs.
- Use edge distance, not just center distance. Solve SDF level geometry for smooth-min pressure k; k is not neck thickness.
- Latch split topology until a new logical transition.
- Initial hypotheses: merge threshold 0.08 heights, split threshold 0.24; geometry response 0.42 s, neck 0.22 s, residual deformation 0.34 s. These are HyperLiquid choices, not measured Apple constants. Current user-selected timing differs; see REVERSE_ENGINEERING.md.
- User instructions restricting bridges to release/automatic transitions override the generic interactive reference prompt.
- Do not restore the cancelled camera-height card placement or simulate a fullscreen app using a second overlay island.

Public spring references: [WWDC23 Animate with springs](https://developer.apple.com/videos/play/wwdc2023/10158/), [SwiftUI Spring](https://developer.apple.com/documentation/swiftui/spring), [CASpringAnimation](https://developer.apple.com/documentation/quartzcore/caspringanimation). SDF smooth union is an independent implementation choice, not a disclosed Apple renderer.
