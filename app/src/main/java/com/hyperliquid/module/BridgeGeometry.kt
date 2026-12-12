package com.hyperliquid.module

import kotlin.math.*

/** Native compact state classification and bounds shared by the adapter. */
object BridgeGeometry {
    fun isCommittedTransition(from: String?, to: String?): Boolean {
        val compact = setOf("BigIsland", "SmallIsland")
        return from != to && ((from in compact && to in compact) ||
            (from=="SmallIsland" && to=="Hidden") || (from=="Hidden" && to=="SmallIsland") ||
            (from in setOf("Init", "Empty") && to in compact) ||
            (from in compact && to in setOf("Deleted", "Empty")))
    }
    fun overlaps(a:Bounds,b:Bounds)=a.valid() && b.valid() &&
        a.left<b.right && b.left<a.right && a.top<b.bottom && b.top<a.bottom
    data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
        val cx get() = (left + right) / 2f
        val cy get() = (top + bottom) / 2f
        fun valid() = listOf(left, top, right, bottom).all { it.isFinite() } && width > 0 && height > 0
    }

}
