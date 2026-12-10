package com.hyperliquid.module
import android.os.Bundle
data class Config(val enabled:Boolean=false, val stiffness:Double=250.0, val damping:Double=.72,
 val mass:Double=1.0, val elasticity:Double=.35,
 val collapse:Boolean=true, val collapseBlur:Boolean=true, val pressSpring:Boolean=true, val pressExpansion:Float=.04f,
 val liquidBridge:Boolean=true, val bridgeDuration:Float=.65f, val liquid:LiquidSettings=LiquidSettings()) {
 companion object {
  fun from(b:Bundle): Config {
   val legacy=Config(b.getBoolean("enabled"),b.getFloat("stiffness",250f).toDouble().coerceIn(50.0,800.0),
   b.getFloat("damping",.72f).toDouble().coerceIn(.2,2.0),b.getFloat("mass",1f).toDouble().coerceIn(.2,3.0),
   b.getFloat("elasticity",.35f).toDouble().coerceIn(0.0,1.0),
   b.getBoolean("collapse",true), b.getBoolean("collapseBlur",true), b.getBoolean("pressSpring",true),
   b.getFloat("pressExpansion",.04f).let { if (it.isFinite()) it.coerceIn(.02f,.08f) else .04f }, b.getBoolean("liquidBridge",true),
   b.getFloat("bridgeDuration",.65f).let { if (it.isFinite()) it.coerceIn(.2f,1.5f) else .65f }, LiquidSettings.read({ key, default -> b.getFloat(key,default) }, { key, default -> b.getBoolean(key,default) }))
   if (!b.containsKey("duration")) return legacy
   val spring=SpringParameters.durationBounce(b.getFloat("duration",.42f).toDouble().coerceIn(.15,1.2),
    b.getFloat("bounce",.32f).toDouble().coerceIn(-1.0,.6))
   return legacy.copy(stiffness=spring.stiffness, damping=spring.dampingRatio, mass=spring.mass)
  }
 }
}
