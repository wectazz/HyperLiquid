package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class WindowReturnMotionTest {
    @Test fun firstCapsuleOverlapsTheVisibleWindowEvenWithDelayedNativeDraw() {
        for(hz in listOf(60,90,120,144)) for(delay in listOf(.05,Double.POSITIVE_INFINITY)) {
            val m=WindowReturnMotion(1220.0,2712.0,610.0,1100.0,.8,
                40.0,-1500.0,-.7,610.0,62.0,445.0,106.0,SpringParameters.durationBounce(.42,.32),true)
            var elapsed=-1.0
            repeat(hz*2) {
                val f=m.step(1.0/hz,elapsed>=delay)
                if(elapsed<0 && m.readyForArrival(f)) {
                    assertEquals(1.0,f.alpha,1e-8)
                    elapsed=0.0
                }
                if(elapsed>=0) {
                    if(elapsed<minOf(delay,.07)) assertEquals(1.0,f.alpha,1e-8)
                    elapsed+=1.0/hz
                }
            }
            assertTrue(elapsed>0 && m.complete())
        }
    }
    @Test fun shrinkingAloneCannotFadeAWindowThatHasNotReachedTheIsland() {
        val m=WindowReturnMotion(1220.0,2712.0,610.0,2000.0,.8,
            0.0,20000.0,-.7,610.0,62.0,445.0,106.0,SpringParameters.durationBounce(.42,.32),waitForPosition=true)
        var sawSmallButDistant=false
        repeat(30) {
            val f=m.step(1.0/120)
            if(f.scale<m.targetScale*2 && f.y>62+106*.25) {
                sawSmallButDistant=true
                assertEquals(1.0,f.alpha,1e-9)
                assertFalse(m.readyForArrival(f))
            }
        }
        assertTrue(sawSmallButDistant)
    }
    @Test fun capsulesSwitchOnlyWhenTheWindowHasArrivedButBeforeHandoffEnds() {
        for(hz in listOf(60,120)) {
            val m=motion();var arrived=false;var remainingFrames=0
            repeat(hz*3) {
                val f=m.step(1.0/hz)
                if(m.readyForArrival(f) && !arrived) {
                    assertTrue(f.alpha<.55 && f.scale<=m.targetScale*2.0)
                    assertFalse(m.complete())
                    arrived=true
                }
                if(arrived && !m.complete()) remainingFrames++
            }
            assertTrue(arrived && remainingFrames>=4)
        }
    }
    @Test fun occupiedTargetDoesNotWaitForPositionSettlingBeforePreparingTheCapsule() {
        for(hz in listOf(60,120)) {
            val m=WindowReturnMotion(1220.0,2712.0,610.0,1100.0,.8,
                40.0,-1500.0,-.7,610.0,62.0,392.0,106.0,SpringParameters.durationBounce(.635,.32))
            var arrivalAt=Double.POSITIVE_INFINITY
            repeat(hz) { i ->
                val f=m.step(1.0/hz)
                if(m.readyForArrival(f)) arrivalAt=minOf(arrivalAt,(i+1).toDouble()/hz)
            }
            assertTrue("Arrival delayed: $arrivalAt s at $hz Hz",arrivalAt<.45)
        }
    }
    @Test fun sideCapsulePreparesDuringTheWindowFadeWithoutChangingTheFlight() {
        for(hz in listOf(60,120)) {
            val m=motion();var firstArrival:WindowReturnMotion.Frame?=null
            repeat(hz) {
                val f=m.step(1.0/hz)
                if(firstArrival==null && m.readyForArrival(f)) firstArrival=f
            }
            assertNotNull(firstArrival)
            assertTrue("First arrival alpha=${firstArrival!!.alpha}",firstArrival!!.alpha in .30.. .55)
        }
    }
    @Test fun appearanceSliderChangesArrivalButNeverWindowGeometry() {
        for(hz in listOf(60,120)) {
            fun configured(advance:Double,first:Boolean=false)=WindowReturnMotion(1220.0,2712.0,610.0,1100.0,.8,
                40.0,-1500.0,-.7,610.0,62.0,445.0,106.0,SpringParameters.durationBounce(.635,.32),
                waitForPosition=first,sideArrivalAdvance=advance)
            val motions=listOf(configured(0.0),configured(.6),configured(1.0),configured(2.0))
            val arrival=IntArray(4){-1}
            var earliestAlpha=0.0
            val firstLate=configured(0.0,true);val firstEarly=configured(2.0,true)
            repeat(hz*2) { tick ->
                val frames=motions.map {it.step(1.0/hz)}
                assertEquals(frames[0],frames[1]);assertEquals(frames[0],frames[2]);assertEquals(frames[0],frames[3])
                motions.forEachIndexed { index,m -> if(arrival[index]<0 && m.readyForArrival(frames[index])) {
                    arrival[index]=tick
                    if(index==3) earliestAlpha=frames[index].alpha
                } }
                val a=firstLate.step(1.0/hz);val b=firstEarly.step(1.0/hz)
                assertEquals(a,b);assertEquals(firstLate.readyForArrival(a),firstEarly.readyForArrival(b))
            }
            assertTrue(arrival.all {it>=0})
            assertTrue("Arrival order: ${arrival.toList()}",arrival[3]<arrival[2] && arrival[2]<arrival[1] && arrival[1]<arrival[0])
            assertEquals(1.0,earliestAlpha,0.0)
        }
    }
    private fun motion()=WindowReturnMotion(1220.0,2712.0,610.0,1100.0,.8,
        40.0,-1500.0,-.7,610.0,62.0,445.0,106.0,SpringParameters.durationBounce(.42,.32))
    @Test fun handoffPreservesGeometryAndVelocity() {
        val m=motion();val first=m.step(0.0);val next=m.step(.00001)
        assertEquals(.8,first.scale,1e-10)
        assertEquals(40.0,(next.x-first.x)/.00001,2.0)
        assertEquals(-1500.0,(next.y-first.y)/.00001,2.0)
        assertEquals(-.7,(next.scale-first.scale)/.00001,.02)
    }
    @Test fun wholeWindowShrinksUniformlyAndFinishesInsideTheIsland() {
        for(hz in listOf(60,90,120,144)) {
            val m=motion();var f=m.step(0.0)
            repeat(hz*3) {
                f=m.step(1.0/hz)
                assertTrue(f.scale>0 && f.scale.isFinite())
                assertEquals(1220.0/2712,1220*f.scale/(2712*f.scale),1e-9)
            }
            assertTrue(m.complete())
            assertTrue(1220*f.scale<=445.1 && 2712*f.scale<=106.1)
            assertTrue(f.alpha<.002 && f.blur>0)
        }
    }
}
