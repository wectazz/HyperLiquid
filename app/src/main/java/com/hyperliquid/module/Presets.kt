package com.hyperliquid.module

/** Custom settings are stored separately by the UI; Stock bypasses visual hooks. */
object Presets {
 private val video = SpringParameters.durationBounce(.6024663f.toDouble(), .35426676f.toDouble())
 val names = listOf("Сток", "Как на видео", "Кастом")
 val configurations=linkedMapOf(
  "Сток" to Config(),
  "Как на видео" to Config(
   enabled=true, stiffness=video.stiffness, damping=video.dampingRatio, mass=video.mass,
   elasticity=.65, pressExpansion=.12f, firstArrivalSpeed=.7026882f, sideArrivalAdvance=2f,
   liquid=LiquidSettings(
    thickness=.9974132f,
    length=1.2f,
    curvature=1.9992905f,
    pinch=1f,
    tension=.8516418f,
    viscosity=.9508595f,
    attraction=.35296902f,
    recoil=.35f,
    duration=.44773638f,
    bounce=.30375934f,
    impact=.3f,
    momentum=.35f,
    contentInertia=0f,
    squash=.3f,
    maxStretch=.09619961f,
    mergeThreshold=.097185895f,
    splitThreshold=.2999673f,
   ),
  ),
 )
}
