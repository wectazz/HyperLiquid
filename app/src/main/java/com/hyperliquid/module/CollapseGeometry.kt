package com.hyperliquid.module

import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.sqrt

/** Geometry only; original Xiaomi state callbacks continue to own commit/cancel. */
object CollapseGeometry {
    /** Match a content View's transformed corners to the current native contour. */
    fun fitContent(width: Float, height: Float, layoutX: Float, layoutY: Float, pivotX: Float, pivotY: Float,
        left: Float, top: Float, right: Float, bottom: Float): FloatArray? {
        if (!floatArrayOf(width, height, layoutX, layoutY, pivotX, pivotY, left, top, right, bottom).all { it.isFinite() } ||
            width <= 0 || height <= 0 || right <= left || bottom <= top) return null
        val sx = (right - left) / width
        val sy = (bottom - top) / height
        return floatArrayOf(sx, sy, left - layoutX - pivotX * (1f - sx), top - layoutY - pivotY * (1f - sy))
    }
    /** Xiaomi's background ActualWidth/Height fields are right/bottom coordinates. */
    fun backgroundBounds(tx: Float, ty: Float, left: Float, top: Float, right: Float, bottom: Float): IntArray? {
        val values = floatArrayOf(left + tx, top + ty, right + tx, bottom + ty)
        if (!values.all { it.isFinite() } || right <= left || bottom <= top) return null
        val bounds = values.map { it.toInt() }.toIntArray()
        return bounds.takeIf { it[2] > it[0] && it[3] > it[1] }
    }
    /** Mass is already included in response. FolmeCore does not divide decay by mass. */
    fun springFactors(config: Config): FloatArray = floatArrayOf(
        config.damping.toFloat(), springResponse(config.stiffness, config.mass), 1f,
    )

    fun springResponse(stiffness: Double, mass: Double): Float {
        require(stiffness.isFinite() && stiffness > 0 && mass.isFinite() && mass > 0)
        return (2 * PI * sqrt(mass / stiffness)).toFloat()
    }
    fun progress(upwardDistance: Float, expandedHeight: Float): Float {
        require(upwardDistance.isFinite() && expandedHeight.isFinite() && expandedHeight > 0)
        val t = (abs(upwardDistance) / (expandedHeight * .8f)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun mix(start: Float, end: Float, progress: Float): Float = start + (end - start) * progress
    fun contentAlpha(progress: Float): Float = (1f - progress.coerceIn(0f, 1f).let { it * it })
    fun contentBlur(progress: Float): Float = progress.coerceIn(0f, 1f) * .6f
}
