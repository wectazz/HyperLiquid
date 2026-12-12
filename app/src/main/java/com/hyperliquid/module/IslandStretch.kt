package com.hyperliquid.module

import android.view.Choreographer
import android.view.View

/** Transform the original contour and content together, with the opposite edge anchored. */
internal class IslandStretch(val root:View,private val width:Float,private val left:Float,private val right:Float,positiveLimit:Float,
    private val valid:()->Boolean,private val trace:(String)->Unit,private val onClosed:(IslandStretch)->Unit):Choreographer.FrameCallback {
    private val spring=IslandRubber(width.toDouble(),positiveLimit.toDouble())
    private val sx=root.scaleX
    private val px=root.pivotX
    private var releaseDirection=1.0
    private var time=0L
    private var closed=false
    private val frames=Choreographer.getInstance()
    val finished get()=closed
    init {frames.postFrameCallback(this)}
    fun pull(distance:Double) {if(!closed) spring.pull(distance)}
    fun release() {if(!closed && !spring.released) {releaseDirection=if(spring.extension<0) -1.0 else 1.0;spring.release()}}
    fun close() {
        if(closed) return
        closed=true;frames.removeFrameCallback(this)
        root.scaleX=sx;root.pivotX=px;root.invalidate();onClosed(this)
    }
    override fun doFrame(frameTimeNanos:Long) {
        if(closed) return
        runCatching {
            if(!root.isAttachedToWindow || !valid()) {close();return}
            if(time!=0L) spring.step((frameTimeNanos-time)/1e9)
            time=frameTimeNanos
            val direction=if(spring.released) releaseDirection else if(spring.extension<0) -1.0 else 1.0
            root.pivotX=if(direction<0) right else left
            root.scaleX=sx*(1+spring.extension*direction/width).toFloat()
            (root.parent as? View)?.postInvalidateOnAnimation()
            if(spring.resting()) close() else frames.postFrameCallback(this)
        }.onFailure {close();trace("secondarySwipe stretch restored after ${it.javaClass.simpleName}")}
    }
}
