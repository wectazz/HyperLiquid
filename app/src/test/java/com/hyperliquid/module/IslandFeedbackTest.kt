package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class IslandFeedbackTest {
    @Test fun startsAtRestGrowsSmoothlyAndSettlesAtDifferentRefreshRates() {
        for(hz in listOf(60,90,120,144)) {
            val pulse=IslandFeedback()
            assertEquals(0.0,pulse.growth,0.0)
            var previous=0.0;var peak=0.0
            repeat(hz*2) {
                pulse.step(1.0/hz)
                assertTrue(kotlin.math.abs(pulse.growth-previous)<.012)
                peak=maxOf(peak,pulse.growth);previous=pulse.growth
            }
            assertTrue(peak in .05.. .075)
            assertTrue(pulse.resting())
        }
    }
    @Test fun repeatedRequestsPreservePositionAndKeepTheGrowthBounded() {
        val pulse=IslandFeedback()
        repeat(30) {
            pulse.step(1.0/60)
            val before=pulse.growth
            pulse.repeat()
            assertEquals(before,pulse.growth,0.0)
            assertTrue(pulse.growth<.075)
        }
        repeat(120) {pulse.step(1.0/60)}
        assertTrue(pulse.resting())
    }
}
