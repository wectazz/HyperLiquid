package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class LiquidPhysicsTest {
    private val a=LiquidSdf.Shape(200f,70f,300f,100f)
    private fun b(gap: Float)=LiquidSdf.Shape(400f+gap,70f,100f,100f)
    @Test fun primitiveDistancesAgreeAtTheBoundaryAndCenter() {
        assertEquals(-10f,LiquidSdf.circle(0f,0f,10f),0f)
        assertEquals(0f,LiquidSdf.ellipse(20f,0f,20f,10f),.001f)
        assertEquals(-10f,LiquidSdf.ellipse(0f,0f,20f,10f),.001f)
        assertEquals(0f,LiquidSdf.capsule(30f,0f,20f,10f),.001f)
        assertEquals(0f,LiquidSdf.distance(a,350f,70f),.001f)
        assertEquals(-50f,LiquidSdf.distance(a,200f,70f),.001f)
    }
    @Test fun smoothUnionSolvesThicknessInsteadOfTreatingItAsK() {
        for (gap in listOf(2f,10f,20f,40f)) for (thickness in listOf(1f,10f,30f,50f)) {
            val right=b(gap);val k=LiquidSdf.smoothing(a,right,thickness)
            assertTrue(k>0f)
            assertEquals(0f,LiquidSdf.distance(a,right,k,350f+gap/2,70f+thickness/2),.001f)
            assertTrue(LiquidSdf.distance(a,right,k,350f+gap/2,70f)<0f)
        }
    }
    @Test fun smoothingIsContinuousThroughPinchAndTipsRetractAfterSeparation() {
        val right=b(16f)
        val before=LiquidSdf.smoothing(a,right,.0001f)
        val at=LiquidSdf.smoothing(a,right,0f)
        val after=LiquidSdf.smoothing(a,right,-.0001f)
        assertEquals(before,at,.001f);assertEquals(at,after,.001f)
        assertTrue(after>0f)
        var previous=after
        for (i in 1..33) {
            val k=LiquidSdf.smoothing(a,right,-i.toFloat())
            assertTrue(k<previous)
            assertTrue(LiquidSdf.distance(a,right,k,358f,70f)>0f)
            previous=k
        }
        assertTrue(previous<.05f)
    }
    @Test fun settingsRejectNaNAndEnforceDifferentThresholds() {
        val settings=LiquidSettings.read({_,_->Float.NaN},{_,d->d})
        assertEquals(LiquidSettings(),settings)
        val extreme=LiquidSettings.read({_,_->Float.MAX_VALUE},{_,d->d})
        assertTrue(extreme.mergeThreshold<extreme.splitThreshold)
        assertTrue(extreme.duration<=.8f)
    }
    @Test fun nativeGapRecoilCannotReconnectAfterPinchOff() {
        for (hz in listOf(60,90,120,144)) {
            val pair=LiquidPair().apply {begin(0.0,true)}
            var broken=false;var maximum=0f
            for (i in 0..hz*2) {
                val t=i.toDouble()/hz
                val gap=if(t<.2) 12f+200f*t.toFloat() else 16f+32f*exp(-5f*(t-.2).toFloat())*abs(cos(20*t)).toFloat()
                val f=pair.sample(t,a,b(gap),LiquidSettings(),.65f)
                maximum=max(maximum,f.thickness)
                if(f.phase==LiquidPhase.PINCH_OFF || f.phase==LiquidPhase.SETTLING || f.phase==LiquidPhase.SEPARATED) broken=true
                if(broken) {
                    assertEquals(0f,f.thickness,0f)
                    val middle=(f.a.x+f.a.width/2+f.b.x-f.b.width/2)/2
                    assertTrue(LiquidSdf.distance(f.a,f.b,f.smoothing,middle,(f.a.y+f.b.y)/2) >= -.001f)
                }
                assertTrue(f.a.valid() && f.b.valid())
            }
            assertTrue("split must finish at $hz Hz",broken);assertTrue("visible neck at $hz Hz: $maximum",maximum>10f)
        }
    }
    @Test fun unionContourKeepsMovingThroughTheSaddleWithoutParkingAtZeroThickness() {
        for(hz in listOf(60,90,120,144)) {
            val pair=LiquidPair().apply {begin(0.0,true)}
            var previous=Float.POSITIVE_INFINITY
            var crossed=false;var atBreak=0f;var afterBreak=0f;var sinceBreak=0
            for(i in 0..hz*2) {
                val f=pair.sample(i.toDouble()/hz,a,b(16f),LiquidSettings(),.65f)
                if(i.toDouble()/hz>.4 && f.smoothing>.05f) assertTrue(f.smoothing<previous)
                previous=f.smoothing
                if(f.phase==LiquidPhase.PINCH_OFF) {crossed=true;atBreak=f.smoothing}
                if(crossed && sinceBreak++==hz/10) afterBreak=f.smoothing
            }
            assertTrue(crossed);assertTrue(atBreak>0f)
            assertTrue("tips must continue retracting in the next 100ms",afterBreak<atBreak*.65f)
        }
    }
    @Test fun handoffEndsOnlyAfterTheContourMatchesNativeGeometry() {
        val pair=LiquidPair().apply {begin(0.0,true)}
        var previous: LiquidPair.Frame?=null
        var seenActive=false
        repeat(300) { i ->
            val f=pair.sample(i/120.0,a,b(16f),LiquidSettings(),.65f)
            if(f.active) seenActive=true
            if(seenActive && previous?.active==true && !f.active) {
                assertEquals(a.width,f.a.width,.001f)
                assertEquals(a.height,f.a.height,.001f)
                assertEquals(a.radius,f.a.radius,.001f)
                assertTrue(previous!!.smoothing<.05f)
            }
            previous=f
        }
        assertTrue(seenActive);assertFalse(previous!!.active)
    }
    @Test fun mergeThresholdControlsFusionWithoutChangingNativeTargets() {
        fun result(threshold: Float): LiquidPair.Frame {
            val pair=LiquidPair().apply {begin(0.0,false)}
            var result=pair.sample(0.0,a,b(10f),LiquidSettings(mergeThreshold=threshold),.65f)
            repeat(10) {result=pair.sample((it+1)/120.0,a,b(10f),LiquidSettings(mergeThreshold=threshold),.65f)}
            return result
        }
        assertEquals(0f,result(.05f).smoothing,0f)
        assertTrue(result(.15f).smoothing>0f)
    }
    @Test fun disabledDirectionNeverDrawsAConnector() {
        for (split in listOf(true,false)) {
            val pair=LiquidPair().apply {begin(0.0,split)}
            repeat(120) {
                val f=pair.sample(it/120.0,a,b(5f),LiquidSettings(split=false,merge=false),.65f)
                assertFalse(f.active);assertEquals(0f,f.thickness,0f)
            }
        }
    }
    @Test fun boundedSquashPreservesAreaAndNoIdleSceneRuns() {
        val pair=LiquidPair()
        val f=pair.sample(0.0,a,b(12f),LiquidSettings(),.65f)
        assertFalse(f.active)
        pair.begin(.1,true)
        repeat(150) {
            val frame=pair.sample(.1+it/120.0,a,b(12f+it),LiquidSettings(squash=1f,impact=1f,momentum=1f),.65f)
            assertEquals(a.width*a.height,frame.a.width*frame.a.height,.01f)
            assertTrue(frame.a.width in a.width*.8f..a.width*1.2f)
        }
    }
}
