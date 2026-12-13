package com.hyperliquid.module

object SecondarySwipePolicy {
    // Fade only in the final few dp. A spring crossing the cutout must not flash back.
    class CutoutFade(val left:Float,val top:Float,val right:Float,val bottom:Float,val fadePx:Float) {
        private var opacity=1f
        fun sample(l:Float,t:Float,r:Float,b:Float):Float {
            val outside=maxOf(maxOf(left-l,top-t),maxOf(r-right,b-bottom))
            opacity=minOf(opacity,((outside-.5f)/fadePx).coerceIn(0f,1f))
            return opacity
        }
    }
    fun visibleFraction(left:Float,right:Float,edge:Float)=if(right>left) ((right-edge)/(right-left)).coerceIn(0f,1f) else 0f
    fun absorbed(left:Float,right:Float,primaryLeft:Float,primaryRight:Float)=
        left>=primaryLeft && right<=primaryRight && right>left
    fun clipStart(edge:Float,left:Int,right:Int)=kotlin.math.ceil(edge.toDouble()).toInt().coerceIn(left,right)
    fun mergeCenter(primaryLeft:Float,primaryRight:Float,smallWidth:Float):Float =
        (primaryRight-smallWidth*.55f).coerceAtLeast((primaryLeft+primaryRight)/2)
    fun primaryTarget(big:Boolean,small:Boolean,defaultArea:Boolean)=!small && (big || defaultArea)
    enum class Action { HIDE_PRIMARY, HIDE_SECONDARY, RESTORE, STRETCH, NATIVE }
    fun action(event:String?,primary:Boolean,secondary:Boolean,hasPrimary:Boolean,hasSecondary:Boolean,hiddenAvailable:Boolean):Action {
        if(!hasPrimary || (!primary && !secondary)) return Action.NATIVE
        if(primary && !hasSecondary && (event=="SwipeLeft" || (event=="SwipeRight" && !hiddenAvailable)))
            return Action.HIDE_PRIMARY
        if(primary && event=="SwipeLeft") return Action.STRETCH
        if(secondary && event=="SwipeLeft" && hasSecondary) return Action.HIDE_SECONDARY
        if((primary && event=="SwipeRight") || (secondary && event=="SwipeRight"))
            return if(hiddenAvailable && (!hasSecondary || secondary)) Action.RESTORE else Action.STRETCH
        return Action.NATIVE
    }
}
