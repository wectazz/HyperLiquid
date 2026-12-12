package com.hyperliquid.module

object SecondarySwipePolicy {
    fun visibleFraction(left:Float,right:Float,edge:Float)=if(right>left) ((right-edge)/(right-left)).coerceIn(0f,1f) else 0f
    fun absorbed(left:Float,right:Float,primaryLeft:Float,primaryRight:Float)=
        left>=primaryLeft && right<=primaryRight && right>left
    fun clipStart(edge:Float,left:Int,right:Int)=kotlin.math.ceil(edge.toDouble()).toInt().coerceIn(left,right)
    fun mergeCenter(primaryLeft:Float,primaryRight:Float,smallWidth:Float):Float =
        (primaryRight-smallWidth*.55f).coerceAtLeast((primaryLeft+primaryRight)/2)
    fun idlePrimaryLeft(event:String?,touchedPrimary:Boolean)=event=="SwipeLeft" && touchedPrimary
    fun hide(event:String?,touchedSecondary:Boolean,hasSecondary:Boolean)=event=="SwipeLeft" && touchedSecondary && hasSecondary
    fun restore(event:String?,touchedPrimary:Boolean,emptySecondary:Boolean,hiddenAvailable:Boolean)=
        event=="SwipeRight" && touchedPrimary && emptySecondary && hiddenAvailable
}
