package com.hyperliquid.module

import kotlin.math.*

/** Uniform window geometry: never squeeze one axis or animate a replacement screenshot. */
class WindowReturnMotion(
    val sourceWidth: Double, val sourceHeight: Double,
    x: Double, y: Double, scale: Double, vx: Double, vy: Double, scaleVelocity: Double,
    targetX: Double, targetY: Double, targetWidth: Double, targetHeight: Double,
    parameters: SpringParameters,
    private val waitForPosition: Boolean = false,
    sideArrivalAdvance: Double = .6,
) {
    data class Frame(val x:Double,val y:Double,val scale:Double,val alpha:Double,val blur:Int,val vx:Double,val vy:Double,val scaleVelocity:Double)
    private val advance=if(sideArrivalAdvance.isFinite()) sideArrivalAdvance.coerceIn(0.0,2.0) else .6
    private val cx=Spring(x,vx)
    private val cy=Spring(y,vy)
    private val size=Spring(ln(scale),scaleVelocity/scale)
    private val opacity=Spring(1.0)
    private val startScale=scale
    private val landingX=targetX
    private val landingY=targetY
    private val landingWidth=targetWidth
    private val landingHeight=targetHeight
    private fun nearLanding(x:Double,y:Double)=abs(x-landingX)<=landingWidth*.25 && abs(y-landingY)<=landingHeight*.25
    val targetScale=min(targetWidth/sourceWidth,targetHeight/sourceHeight)
    init {
        require(listOf(sourceWidth,sourceHeight,scale,targetWidth,targetHeight).all {it.isFinite() && it>0})
        require(listOf(x,y,vx,vy,scaleVelocity,targetX,targetY).all {it.isFinite()})
        require(targetScale<scale)
        listOf(cx,cy,size).forEach {it.configure(parameters)}
        cx.retarget(targetX);cy.retarget(targetY);size.retarget(ln(targetScale))
        opacity.configure(SpringParameters.durationBounce(.16,0.0))
    }
    private var firstReady=false
    private var waiting=0.0
    fun step(dt:Double,compactDrawn:Boolean=true): Frame {
        cx.step(dt);cy.step(dt);size.step(dt)
        val scale=exp(size.x).coerceIn(.0001,startScale*1.15)
        val progress=((startScale-scale)/(startScale-targetScale)).coerceIn(0.0,1.0)
        if(waitForPosition) {
            if(progress>.88 && nearLanding(cx.x,cy.x)) firstReady=true
            if(firstReady) {
                waiting+=dt
                // Allow the native view to enter dispatchDraw, with a bounded fallback.
                if(compactDrawn || waiting>=.10) opacity.retarget(0.0)
            }
        } else if(progress>.88) opacity.retarget(0.0)
        opacity.step(dt)
        return Frame(cx.x,cy.x,scale,opacity.x.coerceIn(0.0,1.0),(32*progress).roundToInt(),cx.velocity,cy.velocity,scale*size.velocity)
    }
    // No invisible spring tail may hold the launcher's workspace in interruption mode.
    // Above 1.2 the scale gate permits emergence before the window starts fading.
    fun readyForArrival(frame:Frame)=if(waitForPosition) firstReady else frame.alpha<.1+.75*advance && frame.scale<=targetScale*(1.1+1.5*advance)
    fun complete()=opacity.x<.002
}
