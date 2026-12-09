package com.hyperliquid.module

/** Values are independent immutable configurations; Stock bypasses every visual hook. */
object Presets {
 val configurations=linkedMapOf(
  "iOS Inspired" to Config(true,160.0,.72,1.2,.3),
  "Liquid Pro" to Config(true,70.0,.84,1.4,.65),
  "Elastic" to Config(true,120.0,.4,.9,.8),
  "Silky" to Config(true,65.0,1.0,1.8,.25),
  "Snappy" to Config(true,800.0,.95,.6,.2,collapseBlur=false),
  "HyperFluid" to Config(true,100.0,.62,1.3,.7),
  "Stock" to Config()
 )
}
