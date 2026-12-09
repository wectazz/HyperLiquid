package com.hyperliquid.module

/** Values are independent immutable configurations; Stock bypasses every visual hook. */
object Presets {
 val configurations=linkedMapOf(
  "iOS Inspired" to Config(true,280.0,.78,1.0,.3,.2,true,.4,false),
  "Liquid Pro" to Config(true,180.0,.85,1.4,.65,.3,true,.8,true),
  "Elastic" to Config(true,220.0,.4,.8,.8,.6,true,.45,false),
  "Silky" to Config(true,160.0,1.0,1.2,.25,.1,true,.35,false),
  "Snappy" to Config(true,650.0,.9,.6,.2,.15,false,.2,false),
  "HyperFluid" to Config(true,240.0,.65,1.3,.7,.5,true,.7,true),
  "Stock" to Config()
 )
}
