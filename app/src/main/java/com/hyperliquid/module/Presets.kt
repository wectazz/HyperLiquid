package com.hyperliquid.module

/** Custom settings are stored separately by the UI; Stock bypasses visual hooks. */
object Presets {
 private val video = SpringParameters.durationBounce(.42, .32)
 val names = listOf("Сток", "Как на видео", "Кастом")
 val configurations=linkedMapOf(
  "Сток" to Config(),
  "Как на видео" to Config(true,video.stiffness,video.dampingRatio,video.mass,.65),
 )
}
