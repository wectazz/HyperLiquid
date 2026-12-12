package com.hyperliquid.module

object SecondarySwipePolicy {
    fun visibleFraction(left:Float,right:Float,edge:Float)=if(right>left) ((right-edge)/(right-left)).coerceIn(0f,1f) else 0f
    fun absorbed(left:Float,right:Float,primaryLeft:Float,primaryRight:Float)=
        left>=primaryLeft && right<=primaryRight && right>left
    fun clipStart(edge:Float,left:Int,right:Int)=kotlin.math.ceil(edge.toDouble()).toInt().coerceIn(left,right)
    fun mergeCenter(primaryLeft:Float,primaryRight:Float,smallWidth:Float):Float =
        (primaryRight-smallWidth*.55f).coerceAtLeast((primaryLeft+primaryRight)/2)
    enum class Action { HIDE_PRIMARY, HIDE_SECONDARY, RESTORE, STRETCH, NATIVE }
    fun action(event:String?,primary:Boolean,secondary:Boolean,hasPrimary:Boolean,hasSecondary:Boolean,hiddenAvailable:Boolean):Action {
        if(!hasPrimary || (!primary && !secondary)) return Action.NATIVE
        if(primary && event=="SwipeRight") return Action.HIDE_PRIMARY
        if(secondary && event=="SwipeLeft" && hasSecondary) return Action.HIDE_SECONDARY
        if((primary && event=="SwipeLeft") || (secondary && event=="SwipeRight"))
            return if(hiddenAvailable && (!hasSecondary || secondary)) Action.RESTORE else Action.STRETCH
        return Action.NATIVE
    }
}
