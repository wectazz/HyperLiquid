package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class SpringParametersTest {
    @Test fun matchesApplePublishedConversionExample() {
        val p = SpringParameters.durationBounce(.5, .3)
        assertEquals(1.0, p.mass, 0.0)
        assertEquals(157.9, p.stiffness, .05)
        assertEquals(17.6, p.damping, .05)
        assertEquals(.7, p.dampingRatio, 1e-12)
    }
    @Test fun retargetAndMomentumPreservePositionAndExistingVelocity() {
        val s = Spring().apply { configure(SpringParameters(2.0, 100.0, 10.0)); retarget(10.0); step(.1) }
        val x = s.x; val v = s.velocity
        s.retarget(-4.0)
        assertEquals(x, s.x, 0.0); assertEquals(v, s.velocity, 0.0)
        s.impulse(6.0)
        assertEquals(x, s.x, 0.0); assertEquals(v + 3, s.velocity, 1e-12)
        s.configure(SpringParameters.durationBounce(.6, 0.0))
        assertEquals(v + 3, s.velocity, 1e-12)
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsZeroDuration() {
        SpringParameters.durationBounce(0.0, .3)
    }
}
