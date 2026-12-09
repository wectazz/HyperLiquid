package com.hyperliquid.module

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class NativeSpringFactorsTest {
    @Test fun folmeDecayMatchesPhysicalSpringAtDifferentMasses() {
        for (mass in listOf(.2, .8, 1.0, 1.4, 3.0)) for (damping in listOf(.2, .4, .72)) {
            val config = Config(true, 50.0, damping, mass)
            val factors = CollapseGeometry.springFactors(config)
            // SpringOperator.getParameters and updateValues from the supplied Xiaomi plugin.
            val omega = 2 * PI / factors[1]
            val decay = omega * factors[0] * factors[2]
            val frequency = omega * sqrt(1 - factors[0].toDouble().pow(2))
            for (time in listOf(.1, .3, .7, 1.5)) {
                val reference = Spring().apply {
                    stiffness = config.stiffness; this.mass = mass; this.damping = damping
                    target = 1.0; step(time)
                }
                val nativePosition = 1 - exp(-decay * time) *
                    (cos(frequency * time) + decay / frequency * sin(frequency * time))
                assertEquals("mass=$mass damping=$damping time=$time", reference.x, nativePosition, 1e-6)
            }
        }
    }

    @Test fun videoProfileHasOneSmallReboundAndSettles() {
        val c = Presets.configurations.getValue("Как на видео")
        val spring = Spring().apply {
            stiffness = c.stiffness; damping = c.damping; mass = c.mass; target = 1.0
        }
        var maximum = 0.0
        repeat(120) { spring.step(1.0 / 120); maximum = max(maximum, spring.x) }
        assertTrue(maximum in 1.03..1.08)
        assertEquals(1.0, spring.x, .002)
    }
}
