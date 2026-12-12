package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class IslandRubberTest {
    @Test fun rightStretchLeavesClearanceForAnOccupiedSecondary() {
        val r=IslandRubber(445.0,6.0)
        r.pull(10000.0)
        repeat(120) {r.step(1.0/120);assertTrue(r.extension<=6.0)}
        r.pull(-100.0)
        repeat(120) {r.step(1.0/120)}
        assertTrue(r.extension< -6.0)
        val blocked=IslandRubber(445.0,0.0);blocked.pull(100.0);blocked.step(.5)
        assertEquals(0.0,blocked.extension,0.0)
    }
    @Test fun fingerFollowIsBoundedAndReleaseSettlesAcrossRefreshRates() {
        for(hz in listOf(60,90,120,144)) {
            val r=IslandRubber(445.0)
            r.pull(10000.0)
            assertEquals(0.0,r.extension,0.0)
            repeat(hz) {
                val old=r.extension;r.step(1.0/hz)
                assertTrue(r.extension in 0.0..445*.12)
                assertTrue("Too large a step at $hz Hz: ${r.extension-old}",kotlin.math.abs(r.extension-old)<445*.025)
            }
            val position=r.extension;val velocity=r.velocity
            r.release()
            assertEquals(position,r.extension,0.0);assertEquals(velocity,r.velocity,0.0)
            repeat(hz*2) {r.step(1.0/hz)}
            assertTrue(r.resting())
        }
    }
    @Test fun directionCanReverseAfterAnInitialLeftJitterWithoutResettingMotion() {
        val r=IslandRubber(445.0)
        r.pull(-2.0);r.step(1.0/120)
        assertTrue(r.extension<0)
        val x=r.extension;val v=r.velocity
        r.pull(100.0)
        assertEquals(x,r.extension,0.0);assertEquals(v,r.velocity,0.0)
        repeat(60) {r.step(1.0/120)}
        assertTrue(r.extension>0)
        r.pull(-100.0)
        repeat(60) {r.step(1.0/120)}
        assertTrue(r.extension<0)
    }
    @Test fun retouchPreservesTheCurrentMotion() {
        val r=IslandRubber(445.0);r.pull(100.0);r.step(.03);r.release();r.step(.02)
        val x=r.extension;val v=r.velocity
        r.pull(60.0)
        assertEquals(x,r.extension,0.0);assertEquals(v,r.velocity,0.0)
        assertFalse(r.released)
    }
}
