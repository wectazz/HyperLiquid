package com.hyperliquid.module

/** Values are independent immutable configurations; Stock bypasses every visual hook. */
object Presets {
 val configurations=linkedMapOf(
  "iOS Inspired" to Config(true,280.0,.78,1.0,.3),
  "Liquid Pro" to Config(true,180.0,.85,1.4,.65),
  "Elastic" to Config(true,220.0,.4,.8,.8),
  "Silky" to Config(true,160.0,1.0,1.2,.25),
  "Snappy" to Config(true,650.0,.9,.6,.2,collapseBlur=false),
  "HyperFluid" to Config(true,240.0,.65,1.3,.7),
  "Stock" to Config()
 )
}
