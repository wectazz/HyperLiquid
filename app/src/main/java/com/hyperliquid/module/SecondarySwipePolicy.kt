package com.hyperliquid.module

object SecondarySwipePolicy {
    fun hide(event:String?,touchedSecondary:Boolean,hasSecondary:Boolean)=event=="SwipeLeft" && touchedSecondary && hasSecondary
    fun restore(event:String?,touchedPrimary:Boolean,emptySecondary:Boolean,hiddenAvailable:Boolean)=
        event=="SwipeRight" && touchedPrimary && emptySecondary && hiddenAvailable
}
