# HyperLiquid interface

## Pinned library and actual APIs

Compose Miuix 0.9.5-rc05 is pinned consistently across miuix-ui, miuix-preference, miuix-glass and miuix-icons-symbol. Glass materials arrive through miuix-material, a miuix-glass dependency.

| App element | Actual Miuix API |
| --- | --- |
| Collapsing top bar | GlassTopAppBar |
| Top-bar restart and diagnostics buttons | GlassIconButton |
| Floating bottom navigation | GlassNavigationBar / GlassNavigationItem |
| Settings groups | Modifier.glassPanel, GlassShape, GlassMaterials; stroke=null |
| Profiles and theme selector | GlassDropdownPreference |
| Diagnostics and reset confirmation | GlassDialog |
| Dialog actions | GlassDialogButton: Primary for export, Normal for close, Destructive for reset |
| Toggles and sliders | SwitchPreference / SliderPreference |
| Action/information rows | ArrowPreference / BasicComponent |
| Group headings and text | SmallTitle / Text |
| Icons | MiuixIcons.Symbol, toImageVector |

The pinned version does not confirm the screenshot names MiuixIcons.Glass or GlassSegmentedTabRow; use documented Symbol and GlassTabRow APIs. GlassPanel/GlassSurface labels can refer to glassPanel/glassSurface modifiers rather than identically named composables. Do not add unused toolbars, FABs or tabs just to demonstrate components.

## Rendering and layout

Use one backdrop containing only the opaque page background for Glass panels. Use another recording page/list content for the top bar, navigation and popups. A panel must not record itself into its own blur input. Select material according to the active theme.

Settings panels and dialogs have no outlines. Top action buttons intentionally retain the standard Miuix bloom rim and use GlassDefaults.style(dark) for theme-aware lighting. Unlike settings panel borders, this lit rim is part of the glass material. Dialog buttons have a 12 dp gap. Diagnostics uses Symbol.Info; restart uses Symbol.Refresh and the existing confirmation dialog. Both inherit the top bar material. SmallTitle horizontal padding is 16 dp, replacing the default 28 dp to align with panel row text.

The UI preview was explicitly removed and must not return. Offline technical sequences are allowed. The old Liquid tab was removed; working liquid controls belong to the remaining settings structure. There is no standalone overlay renderer in the app UI; native SystemUI background morphing is separate.

Four destinations use HorizontalPager with independent list/scroll states. Horizontal swipes on page content track the finger. Bottom-bar taps and native indicator swipes animate the pager to the selected destination. The moving pager is recorded once for bar sampling; panels sample a separate opaque background.

## Settings behavior

- Three profiles: Stock, iOS Reference and Custom. Custom values are stored separately and survive switches to fixed profiles.
- General Duration/Bounce affects native geometry and completing capsule transitions. Liquid-local controls adjust local deformation. Bridge tempo is fixed independently of both; the old bridge-duration slider is removed and its saved value ignored.
- Island expansion uses the existing pressExpansion key for presses, first appearances, landings and compact merges/splits (2% to 12%, default 4%). The press toggle controls only touch feedback. No child counter-scaling or content translation compensation.
- Gesture controls include native card narrowing/blur, press growth, bridges and fullscreen return where implemented. Do not add controls with no behavior.
- First capsule speed ranges from 0.5x to 2x and defaults to 1x. It changes only the opening spring on a fullscreen return to an empty island.
- Side-arrival timing is a working setting, not a general notification delay.
- English/Russian UI and a system-default language option remain available. The repository documentation is English by user preference; app localization is unchanged.
- Diagnostics report hook installation/counters; it is not a continuous process-liveness guarantee.
- Settings include theme, diagnostics, report export, reset and a root-based SystemUI restart action. Restart requires explicit confirmation, runs off the UI thread, disables repeated clicks while pending and does not change module preferences. Status/navigation briefly disappear while Android recreates SystemUI.

## Launcher artwork

The supplied black/white artwork replaces the earlier blue/purple vector. Legacy drawable densities are 48/72/96/144/192 px. Adaptive foreground layers are 108/162/216/324/432 px, with a centered 48 dp glyph in a 108 dp viewport, black background, roundIcon and monochrome support. Source artwork is committed; regenerate with scripts/generate_icons.py and Pillow.

## Verification

Build and Lint locally, provide Debug APK, and let the user judge the physical phone. Do not launch an emulator or treat compilation as visual confirmation. Animation history and known limits are in TEST_REPORT.md and COMPATIBILITY.md.

Sources: [Glass surfaces](https://compose-miuix-ui.github.io/miuix/guide/glass), [GlassDialog](https://compose-miuix-ui.github.io/miuix/components/glass/glassdialog), [GlassDropdownPreference](https://compose-miuix-ui.github.io/miuix/components/glass/glassdropdownpreference), [icons](https://compose-miuix-ui.github.io/miuix/guide/icons), [dark screenshots](https://github.com/compose-miuix-ui/miuix/tree/main/assets/dark).
