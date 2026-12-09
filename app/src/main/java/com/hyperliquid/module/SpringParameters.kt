package com.hyperliquid.module

import kotlin.math.PI
import kotlin.math.sqrt

/** Physical coefficients; damping is c, not Folme's damping ratio. */
data class SpringParameters(val mass: Double, val stiffness: Double, val damping: Double) {
    init {
        require(mass.isFinite() && mass > 0 && stiffness.isFinite() && stiffness > 0 && damping.isFinite() && damping >= 0)
    }
    val dampingRatio get() = damping / (2 * sqrt(stiffness * mass))
    val response get() = 2 * PI * sqrt(mass / stiffness)

    companion object {
        fun durationBounce(duration: Double, bounce: Double): SpringParameters {
            require(duration.isFinite() && duration > 0 && bounce.isFinite() && bounce in -1.0..1.0)
            val omega = 2 * PI / duration
            return SpringParameters(1.0, omega * omega, 4 * PI * (1 - bounce) / duration)
        }
    }
}
