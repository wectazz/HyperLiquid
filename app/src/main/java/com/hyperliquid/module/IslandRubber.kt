package com.hyperliquid.module

/** Analytical finger-follow and release spring, in screen pixels. */
class IslandRubber(private val width:Double,private val positiveLimit:Double=width*.12) {
    private val spring=Spring().apply {configure(SpringParameters.durationBounce(.20,0.0))}
    val extension get()=spring.x
    val velocity get()=spring.velocity
    var released=false
        private set
    init {require(width.isFinite() && width>0 && positiveLimit.isFinite() && positiveLimit>=0)}
    fun pull(distance:Double) {
        require(distance.isFinite())
        released=false
        spring.configure(SpringParameters.durationBounce(.20,0.0))
        val limit=if(distance>0) minOf(positiveLimit,width*.12) else width*.12
        spring.retarget(if(limit==0.0) 0.0 else kotlin.math.sign(distance)*rubber(kotlin.math.abs(distance),limit))
    }
    fun release() {
        if(released) return
        released=true
        spring.configure(SpringParameters.durationBounce(.28,.18))
        spring.retarget(0.0)
    }
    fun step(dt:Double)=spring.step(dt)
    fun resting()=released && kotlin.math.abs(extension)<.01 && kotlin.math.abs(velocity)<.1
}
