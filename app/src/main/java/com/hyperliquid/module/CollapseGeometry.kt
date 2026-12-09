package com.hyperliquid.module

import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.sqrt

/** Geometry only; original Xiaomi state callbacks continue to own commit/cancel. */
object CollapseGeometry {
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
    fun contentAlpha(progress: Float): Float = (1f - progress / .8f).coerceIn(0f, 1f)
    fun contentBlur(progress: Float): Float = progress.coerceIn(0f, 1f) * .6f
}
