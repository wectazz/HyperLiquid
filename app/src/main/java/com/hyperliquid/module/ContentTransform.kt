package com.hyperliquid.module

object ContentTransform {
    fun translation(parentScale: Float, parentPivot: Float, childAnchor: Float, original: Float): Float =
        original / parentScale + (childAnchor - parentPivot) * (1f / parentScale - 1f)
}
