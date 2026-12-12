package com.hyperliquid.module

import kotlin.math.abs
import kotlin.math.min

/** A spring grows from rest, then retargets back without a velocity impulse or reset. */
class IslandFeedback {
    private val spring=Spring().apply {configure(SpringParameters.durationBounce(.28,0.0));retarget(.065)}
    private var returning=false
    val growth get()=spring.x
    fun repeat() {returning=false;spring.retarget(.065)}
    fun step(dt:Double) {
        require(dt.isFinite() && dt>=0)
        var left=min(dt,2.0)
        while(left>0) {
            val slice=min(left,1.0/240)
            spring.step(slice);left-=slice
            if(!returning && spring.x>=.065*.85) {returning=true;spring.retarget(0.0)}
        }
    }
    fun resting()=returning && abs(spring.x)<.00015 && abs(spring.velocity)<.003
}
