# Island motion reference

Source: the user-supplied 6YGG88js0lljfR3S.mp4, 21.38 seconds, 1080 x 864, nominally 60 fps. Whole-video overview frames and top-region samples at 0.1-second intervals over 2-6 seconds were inspected. This is a visual reference, not proof of a particular device or video's provenance.

## Observed transitions

| Interval | Visible behavior |
| --- | --- |
| 2.0-2.9 s | Central capsule and a separate timer capsule on the right |
| Around 3.0 s | Organic thin connection as the parts converge |
| 3.1-3.4 s | Unified capsule changes width; content temporarily loses sharpness |
| 3.5-4.9 s | Three parts: small left, large center, small right |
| Around 5.1 s | Parts converge with connections at both sides |
| 5.2-5.5 s | Unified capsule changes width continuously |
| 5.6-5.9 s | Central/right split repeats |
| Around 14.7 s | Expanded timer controls |
| Around 18.7 s | Expanded route card |

Times are approximate. Shape, spacing and content change together. These frames do not determine exact mass, stiffness, damping or the private SDF implementation.

## Dense return sequence

On December 10, 48 source frames, numbers 1128-1175 (18.8-19.583 s), were additionally inspected at 1/60-second spacing. Around 18.85-19.0 s the route card shrinks in both dimensions while its content blurs. It reaches a compact form around 19.0-19.1 s, followed by island resizing and separation. Total group width must not be mistaken for the main capsule's own width.

The initial 0.4.0 reference profile used duration 0.42 s and bounce 0.32. These were calibration choices with a small calculated overshoot, not recovered Apple constants. Later implementation and user decisions are documented in CHANGELOG.md and REVERSE_ENGINEERING.md.

## Implementation implications and limits

- Use actual activities and native states; do not invent decorative activities.
- Morph the shared outline, neck, separation and settling gap.
- Preserve current geometry and velocity when retargeted.
- Coordinate card transitions with actual Xiaomi states.
- Keep content movement coherent; do not blur all text merely to change a background.
- No finger is visible. Finger following, rubber and release timing cannot be established from this reference alone.
- Current user instructions allow bridges after release/automatic transitions, not under the finger.
- Exact reference matching and all multi-activity cases remain unverified. No UI preview or emulator is required.

Reference videos and extracted frames are not committed. Local analysis is under ignored tools/video-reference/.
