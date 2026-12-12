package com.hyperliquid.module

object SecondarySwipePolicy {
    fun mergeCenter(primaryLeft:Float,primaryRight:Float,smallWidth:Float):Float =
        (primaryRight-smallWidth*.55f).coerceAtLeast((primaryLeft+primaryRight)/2)
    fun idlePrimaryLeft(event:String?,touchedPrimary:Boolean,hasHidden:Boolean)=event=="SwipeLeft" && touchedPrimary && !hasHidden
    fun hide(event:String?,touchedSecondary:Boolean,hasSecondary:Boolean)=event=="SwipeLeft" && touchedSecondary && hasSecondary
    fun restore(event:String?,touchedPrimary:Boolean,emptySecondary:Boolean,hiddenAvailable:Boolean)=
        event=="SwipeRight" && touchedPrimary && emptySecondary && hiddenAvailable
}
