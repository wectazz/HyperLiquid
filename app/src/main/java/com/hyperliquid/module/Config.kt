package com.hyperliquid.module
import android.os.Bundle
data class Config(val enabled:Boolean=false, val stiffness:Double=250.0, val damping:Double=.72,
 val mass:Double=1.0, val elasticity:Double=.35,
 val collapse:Boolean=true, val collapseBlur:Boolean=true, val pressSpring:Boolean=true, val pressExpansion:Float=.04f,
 val liquidBridge:Boolean=true, val liquid:LiquidSettings=LiquidSettings(), val windowReturn:Boolean=true, val windowBlur:Boolean=true, val sideArrivalAdvance:Float=.6f, val firstArrivalSpeed:Float=1f,
 val recorderIsland:Boolean=true) {
 companion object {
  fun from(b:Bundle): Config {
   val legacy=Config(b.getBoolean("enabled"),b.getFloat("stiffness",250f).toDouble().coerceIn(50.0,800.0),
   b.getFloat("damping",.72f).toDouble().coerceIn(.2,2.0),b.getFloat("mass",1f).toDouble().coerceIn(.2,3.0),
   b.getFloat("elasticity",.35f).toDouble().coerceIn(0.0,1.0),
   b.getBoolean("collapse",true), b.getBoolean("collapseBlur",true), b.getBoolean("pressSpring",true),
   b.getFloat("pressExpansion",.04f).let { if (it.isFinite()) it.coerceIn(.02f,.12f) else .04f }, b.getBoolean("liquidBridge",true),
   LiquidSettings.read({ key, default -> b.getFloat(key,default) }, { key, default -> b.getBoolean(key,default) })).copy(
    recorderIsland=b.getBoolean("recorderIsland",true),
    windowReturn=b.getBoolean("windowReturn",true),windowBlur=b.getBoolean("windowBlur",true),
    firstArrivalSpeed=b.getFloat("firstArrivalSpeed",1f).let {if(it.isFinite()) it.coerceIn(.5f,2f) else 1f},
    sideArrivalAdvance=b.getFloat("sideArrivalAdvance",.6f).let {if(it.isFinite()) it.coerceIn(0f,2f) else .6f})
   if (!b.containsKey("duration")) return legacy
   val spring=SpringParameters.durationBounce(b.getFloat("duration",.42f).toDouble().coerceIn(.15,1.2),
    b.getFloat("bounce",.32f).toDouble().coerceIn(-1.0,.6))
   return legacy.copy(stiffness=spring.stiffness, damping=spring.dampingRatio, mass=spring.mass)
  }
 }
}
