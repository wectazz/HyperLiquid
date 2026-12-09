package com.hyperliquid.module

import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.sqrt

/** Geometry only; original Xiaomi state callbacks continue to own commit/cancel. */
object CollapseGeometry {
    /** A bounded fraction of incoming motion compresses the native contour asymmetrically. */
    fun impactVelocities(vx: Double, vy: Double, height: Float, response: Float): FloatArray {
        require(vx.isFinite() && vy.isFinite() && height.isFinite() && height > 0 && response.isFinite() && response > 0)
        val speed = minOf(abs(vy) * .18, height * .4 / response)
        val bias = (vx / (abs(vy) + 1)).coerceIn(-.25, .25)
        return floatArrayOf((-speed * (.5 - bias)).toFloat(), (speed * (.5 + bias)).toFloat(),
            (speed * .25).toFloat(), (-speed * .75).toFloat())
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
    fun contentScale(width: Float, height: Float, targetWidth: Float, targetHeight: Float, progress: Float): Float {
        require(listOf(width, height, targetWidth, targetHeight).all { it.isFinite() && it > 0 })
        return mix(1f, minOf(targetWidth / width, targetHeight / height), progress.coerceIn(0f, 1f))
    }
    fun contentAlpha(progress: Float): Float = (1f - progress.coerceIn(0f, 1f).let { it * it })
    fun contentBlur(progress: Float): Float = progress.coerceIn(0f, 1f) * .6f
}
