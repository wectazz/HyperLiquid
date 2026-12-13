package com.hyperliquid.module

import kotlin.math.abs
import kotlin.math.min

/** A spring grows from rest, then retargets back without a velocity impulse or reset. */
class IslandFeedback(amount:Double) {
    // The critically damped pulse reverses at 85% of its target.
    private val target=amount/.85
    companion object {
        // Solve for the damping ratio from the desired overshoot. Keep the damped
        // frequency constant so changing expansion does not move the first peak.
        fun entry(start:Double,amount:Double,speed:Double):Spring {
            val distance=maxOf(1.0-start,.40)
            val decay=kotlin.math.ln(distance/amount)/Math.PI
            val ratio=decay/kotlin.math.hypot(1.0,decay)
            val duration=.30*kotlin.math.sqrt(1-ratio*ratio)/kotlin.math.sqrt(1-.61*.61)/speed
            return Spring(1-distance).apply {
                configure(SpringParameters.durationBounce(duration,1-ratio))
                retarget(1.0)
            }
        }
    }
    private val spring=Spring().apply {configure(SpringParameters.durationBounce(.28,0.0));retarget(this@IslandFeedback.target)}
    private var returning=false
    val growth get()=spring.x
    fun repeat() {returning=false;spring.retarget(this@IslandFeedback.target)}
    fun step(dt:Double) {
        require(dt.isFinite() && dt>=0)
        var left=min(dt,2.0)
        while(left>0) {
            val slice=min(left,1.0/240)
            spring.step(slice);left-=slice
            if(!returning && spring.x>=target*.85) {returning=true;spring.retarget(0.0)}
        }
    }
    fun resting()=returning && abs(spring.x)<.00015 && abs(spring.velocity)<.003
}
