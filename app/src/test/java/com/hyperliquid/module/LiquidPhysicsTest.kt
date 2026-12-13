package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class LiquidPhysicsTest {
    @Test fun productionSplitUsesOriginalTimingAndRetractsContinuously() {
        val pair=LiquidPair().apply {begin(0.0,true)}
        val main=LiquidSdf.Shape(583.5f,62f,445f,106f)
        val circle=LiquidSdf.Shape(882f,62f,106f,106f)
        var neckStart=Double.NaN;var pinch=Double.NaN;var breakK=0f;var nextK=0f
        for(i in 0..180) {
            val t=i/120.0
            val f=pair.sample(t,main,circle,LiquidSettings(),LiquidPair.TRANSITION_RESPONSE,LiquidPair.NECK_RESPONSE)
            if(f.phase==LiquidPhase.NECKING && neckStart.isNaN()) neckStart=t
            if(f.phase==LiquidPhase.PINCH_OFF) {pinch=t;breakK=f.smoothing}
            if(pinch.isFinite() && t>pinch && nextK==0f) nextK=f.smoothing
        }
        assertTrue("unexpected split duration: ${pinch-neckStart}",pinch-neckStart in .17.. .19)
        assertTrue("detached tips must not be cut off after pinch: $breakK->$nextK",nextK>0f)
    }

    @Test fun movingSecondaryUsesOriginalTimingWithoutRejoiningOnRecoil() {
        for(hz in listOf(60,90,120,144)) for(settings in listOf(
            LiquidSettings(),LiquidSettings(tension=.3f,viscosity=1.5f))) {
            val pair=LiquidPair().apply { begin(0.0,true) }
            val main=LiquidSdf.Shape(583.5f,62f,445f,106f)
            var joinedAt=Double.NaN
            var brokeAt=Double.NaN
            var tail=false
            for(i in 0..hz) {
                val t=i.toDouble()/hz
                // The right circle exits overlap, overshoots, then settles at a 23 px gap.
                val gap=if(t<.24) min(35.0,-32+310*t) else max(23.0,35-95*(t-.24))
                val circle=LiquidSdf.Shape(859f+gap.toFloat(),62f,106f,106f)
                val f=pair.sample(t,main,circle,settings,LiquidPair.TRANSITION_RESPONSE,LiquidPair.NECK_RESPONSE)
                if(f.phase==LiquidPhase.NECKING && joinedAt.isNaN()) joinedAt=t
                if(f.phase==LiquidPhase.PINCH_OFF) brokeAt=t
                if(t>brokeAt) {
                    if(f.smoothing>0f) tail=true
                    assertTrue(LiquidSdf.distance(f.a,f.b,f.smoothing,806f+gap.toFloat()/2,62f)>0f)
                }
            }
            val expected=if(settings.tension==1f) .1791 else .4108
            assertEquals("connected duration at $hz Hz",expected,brokeAt-joinedAt,1.1/hz)
            assertTrue(tail)
        }
    }

    @Test fun detachedVisibleEndpointRetractsWithoutAFirstFrameCollapse() {
        fun reach(f:LiquidPair.Frame):Float {
            val y=62f
            var lo=806f;var hi=(806f+829f)/2
            repeat(22) {val x=(lo+hi)/2;if(LiquidSdf.distance(f.a,f.b,f.smoothing,x,y)<0f) lo=x else hi=x}
            return (lo+hi)/2-806f
        }
        for(hz in listOf(60,90,120,144)) {
            val pair=LiquidPair().apply {begin(0.0,true)}
            val main=LiquidSdf.Shape(583.5f,62f,445f,106f)
            val circle=LiquidSdf.Shape(882f,62f,106f,106f)
            var brokenAt=-1;var atBreak=0f;var next=0f;var previous=Float.POSITIVE_INFINITY
            for(i in 0..hz*2) {
                val f=pair.sample(i.toDouble()/hz,main,circle,LiquidSettings(impact=0f,momentum=0f,squash=0f,attraction=0f),.65f,.26f)
                if(f.phase==LiquidPhase.PINCH_OFF && brokenAt<0) {brokenAt=i;atBreak=reach(f)}
                if(brokenAt>=0) {
                    val r=reach(f)
                    assertTrue("tip moved out again at $hz Hz: $previous->$r",r<=previous+.02f)
                    previous=r
                    if(i==brokenAt+1) next=r
                }
            }
            assertTrue(brokenAt>=0)
            assertTrue("tip collapsed on first frame at $hz Hz: $atBreak->$next",next>atBreak*.65f && next<atBreak)
            assertTrue("tip must disappear into native contour",previous<.02f)
        }
    }

    @Test fun detachedTipReachHasNoPressureThresholdJump() {
        val main=LiquidSdf.Shape(583.5f,62f,445f,106f)
        val circle=LiquidSdf.Shape(882f,62f,106f,106f)
        for(remaining in listOf(.9f,.6f,.2f,.05f,.001f)) {
            val k=LiquidSdf.detachedSmoothing(main,circle,remaining)
            val targetX=806f+23f*.5f*remaining
            assertEquals("actual visible endpoint",0f,LiquidSdf.distance(main,circle,k,targetX,62f),.002f)
        }
        assertEquals(0f,LiquidSdf.detachedSmoothing(main,circle,0f),0f)
    }

    @Test fun rasterContourDoesNotLeaveAConnectedStrokeAfterPinchOff() {
        val pair=LiquidPair().apply {begin(0.0,true)}
        val left=LiquidSdf.Shape(200f,70f,100f,100f)
        val right=LiquidSdf.Shape(318f,70f,100f,100f)
        var checked=false
        for(i in 0..120) {
            val f=pair.sample(i/120.0,left,right,LiquidSettings(),.65f,.35f)
            if(f.phase==LiquidPhase.PINCH_OFF) {
                val distance=LiquidSdf.rasterDistance(f.a,f.b,f.smoothing,259f,70f)
                assertTrue("Stroke must not fill the separated saddle: $distance",distance>.7f)
                checked=true
            }
        }
        assertTrue(checked)
    }
    @Test fun mergeAfterARecentSplitIsVisibleBeforeTheCircleOverlaps() {
        val pair=LiquidPair().apply {begin(0.0,true)}
        val main=LiquidSdf.Shape(583.5f,62f,445f,106f)
        val circle=LiquidSdf.Shape(877f,62f,106f,106f)
        for(i in 0..96) pair.sample(i/120.0,main,circle,LiquidSettings(),.65f,.35f)
        pair.begin(.8,false,true)
        var neck=0f
        for(i in 0..6) neck=maxOf(neck,pair.sample(.8+i/120.0,main,circle.copy(x=circle.x-240f*i/120f),LiquidSettings(),.65f,.35f).thickness)
        assertTrue("merge must not wait for the previous handoff fade to recover",neck>8f)
    }
    @Test fun manualOverlapKeepsASmoothJunctionButDoesNotInflateAFullyAbsorbedCircle() {
        val main=LiquidSdf.Shape(583.5f,62f,445f,106f)
        assertEquals(0f,LiquidSdf.overlapSmoothing(main,LiquidSdf.Shape(877f,62f,106f,106f)),0f)
        assertTrue(LiquidSdf.overlapSmoothing(main,LiquidSdf.Shape(820f,62f,106f,106f))>0f)
        assertEquals(0f,LiquidSdf.overlapSmoothing(main,LiquidSdf.Shape(747f,62f,106f,106f)),0f)
    }
    @Test fun releasedManualMergeWaitsForApproachInsteadOfPoppingAcrossIdleGap() {
        val pair=LiquidPair().apply {begin(0.0,false,true)}
        val main=LiquidSdf.Shape(583.5f,62f,445f,106f)
        var maximum=0f
        for(i in 0..15) {
            val t=i/120.0
            val circle=LiquidSdf.Shape(881f-240f*t.toFloat(),62f,106f,106f)
            val f=pair.sample(t,main,circle,LiquidSettings(),.65f,.26f)
            if(t<.012) assertEquals("no early pressure pop",0f,f.smoothing,0f)
            if(t<.02) assertEquals("do not connect across idle gap",0f,f.thickness,0f)
            maximum=max(maximum,f.thickness)
        }
        assertTrue("merge must still join during native approach",maximum>8f)
    }

    @Test fun lastRetractionReachesTheNativeFillWithoutAnAsymptoticWait() {
        for(hz in listOf(60,90,120,144)) {
            val pair=LiquidPair().apply {begin(0.0,true)}
            val main=LiquidSdf.Shape(583.5f,62f,445f,106f)
            val circle=LiquidSdf.Shape(881f,62f,106f,106f)
            var pinch=Double.NaN;var ended=Double.NaN;var before:LiquidPair.Frame?=null
            for(i in 0..hz*2) {
                val t=i.toDouble()/hz
                val f=pair.sample(t,main,circle,LiquidSettings(),.65f,.26f)
                if(f.phase==LiquidPhase.PINCH_OFF) pinch=t
                if(pinch.isFinite() && f.smoothing==0f && ended.isNaN()) ended=t
                if(pinch.isFinite() && ended.isNaN()) before=f
            }
            assertTrue("tip tail must finish within 170 ms at $hz Hz: ${ended-pinch}",ended-pinch in .06.. .17)
            // k may drop from native gap to zero, but there must be no visible tip at that handoff.
            val last=before!!
            assertTrue("last visible tip must be below 0.6 px before handoff",
                LiquidSdf.distance(last.a,last.b,last.smoothing,last.a.x+last.a.width/2+.6f,last.a.y)>=0f)
        }
    }
    private val a=LiquidSdf.Shape(200f,70f,300f,100f)
    private fun b(gap: Float)=LiquidSdf.Shape(400f+gap,70f,100f,100f)
    @Test fun actualNeckThicknessKeepsNarrowingAtDifferentFrameRates() {
        for(hz in listOf(30,60,120,144)) for(response in listOf(.2f,1.5f)) {
            val pair=LiquidPair().apply {begin(0.0,true)}
            var previous=Float.POSITIVE_INFINITY;var narrowing=false
            var start=Double.NaN;var pinch=Double.NaN
            for(i in 0..hz*4) {
                val t=i.toDouble()/hz
                val f=pair.sample(t,a,b(12f),LiquidSettings(),response*1.9f,response)
                if(f.phase==LiquidPhase.NECKING) {
                    if(start.isNaN()) start=t
                    if(narrowing) assertTrue("$hz Hz / $response: $previous -> ${f.thickness}",f.thickness<previous)
                    narrowing=true;previous=f.thickness
                }
                if(f.phase==LiquidPhase.PINCH_OFF && pinch.isNaN()) pinch=t
            }
            assertTrue("connected duration must follow control: $hz Hz / $response / ${pinch-start}",
                start.isFinite() && pinch.isFinite() && abs((pinch-start)-response*.995)<2.0/hz)
        }
    }
    @Test fun connectedNeckNarrowsAtConstantSpeedIncludingItsLastFrames() {
        for(hz in listOf(30,60,120,144)) {
            val pair=LiquidPair().apply {begin(0.0,true)}
            var previous:Float?=null
            val speeds=mutableListOf<Float>()
            for(i in 0..hz*2) {
                val t=i.toDouble()/hz
                val f=pair.sample(t,a,b(12f+2f*sin(i*.1f)),LiquidSettings(),.65f,.35f)
                if(f.phase==LiquidPhase.NECKING && f.thickness>.3f) {
                    previous?.let {speeds+=(it-f.thickness)*hz}
                    previous=f.thickness
                }
            }
            assertTrue(speeds.size>=4)
            assertTrue("Speed varied at $hz Hz: $speeds",speeds.min()>0 && speeds.max()<speeds.min()*1.04f)
        }
    }
    @Test fun rapidFormationMomentumDoesNotProlongGrowthBeforeThinning() {
        val pair=LiquidPair().apply {begin(0.0,true)}
        var first=Double.NaN;var peakAt=0.0;var peak=0f
        for(i in 0..960) {
            val t=i/120.0
            val f=pair.sample(t,a,b(12f),LiquidSettings(),2.85f,1.5f)
            if(f.thickness>1f && first.isNaN()) first=t
            if(f.thickness>peak) {peak=f.thickness;peakAt=t}
        }
        assertTrue("formation momentum must turn into thinning promptly: ${peakAt-first}",peakAt-first<.10)
    }
    @Test fun pressureLimitKeepsMovingBelowTheMaximumAndIsSmoothAtPinchOff() {
        val saddle=32f;val maximum=60f
        var previous=Float.POSITIVE_INFINITY
        for(k in listOf(160f,140f,120f,100f,80f,60f,40f,32f,24f)) {
            val limited=LiquidSdf.limitSmoothing(k,saddle,maximum)
            assertTrue(limited<previous)
            assertTrue(limited<=maximum)
            previous=limited
        }
        assertEquals(saddle,LiquidSdf.limitSmoothing(saddle,saddle,maximum),0f)
        val epsilon=.01f
        val before=(LiquidSdf.limitSmoothing(saddle+epsilon,saddle,maximum)-saddle)/epsilon
        val after=(saddle-LiquidSdf.limitSmoothing(saddle-epsilon,saddle,maximum))/epsilon
        assertEquals(before,after,.002f)
    }
    @Test fun bridgeDurationExtendsTheFormedNeckInsteadOfSlowingItsAppearance() {
        fun connectedDuration(response: Float): Pair<Double,Double> {
            val pair=LiquidPair().apply {begin(0.0,true)}
            var visible=Double.NaN;var pinch=Double.NaN
            for(i in 0..960) {
                val t=i/120.0
                val f=pair.sample(t,a,b(12f),LiquidSettings(),response*1.9f,response)
                if(f.thickness>1f && visible.isNaN()) visible=t
                if(f.phase==LiquidPhase.PINCH_OFF && pinch.isNaN()) pinch=t
            }
            assertTrue(visible.isFinite() && pinch.isFinite())
            return visible to pinch-visible
        }
        val short=connectedDuration(.2f);val middle=connectedDuration(.65f);val long=connectedDuration(1.5f)
        println("Bridge formation/connected times: 0.2=$short 0.65=$middle 1.5=$long")
        assertTrue("formation must stay fast",long.first-short.first<.04)
        assertTrue("duration must extend the connected effect: $short $middle $long",long.second>short.second*2 && middle.second>short.second)
    }
    @Test fun nativeGapRecoilCannotPinTheRetractingTipsAtTheSaddle() {
        val pair=LiquidPair().apply {begin(0.0,true)}
        var breakFrame=-1;var first=Float.NaN;var later=Float.NaN
        for(i in 0..480) {
            val rebound=if(breakFrame<0) 0f else ((i-breakFrame)/5f).coerceIn(0f,1f)
            val f=pair.sample(i/120.0,a,b(16f-12f*rebound),LiquidSettings(),1.2f)
            if(f.phase==LiquidPhase.PINCH_OFF && breakFrame<0) breakFrame=i
            val saddle=LiquidSdf.smoothing(f.a,f.b,0f)
            if(breakFrame>=0 && saddle>0f) {
                if(i==breakFrame+6) first=f.smoothing/saddle
                if(i==breakFrame+18) later=f.smoothing/saddle
            }
        }
        assertTrue("native recoil must not hold tips on the saddle: $first -> $later",later<first-.05f)
    }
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
                val gap=if(t<.2) -8f+300f*t.toFloat() else 16f+32f*exp(-5f*(t-.2).toFloat())*abs(cos(20*t)).toFloat()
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
    @Test fun defaultDeformationAlsoRetractsTheActualTipInsteadOfOnlyPressure() {
        fun fraction(f:LiquidPair.Frame):Float {
            val y=(f.a.y+f.b.y)/2f
            var lo=f.a.x;var hi=f.a.x+f.a.width/2+abs(f.a.tip)+2f
            repeat(22) {val x=(lo+hi)/2;if(LiquidSdf.distance(f.a,x,y)<0) lo=x else hi=x}
            val start=(lo+hi)/2
            lo=f.b.x-f.b.width/2-abs(f.b.tip)-2f;hi=f.b.x
            repeat(22) {val x=(lo+hi)/2;if(LiquidSdf.distance(f.b,x,y)>0) lo=x else hi=x}
            val end=(lo+hi)/2
            lo=start;hi=(start+end)/2
            repeat(22) {val x=(lo+hi)/2;if(LiquidSdf.distance(f.a,f.b,f.smoothing,x,y)<0) lo=x else hi=x}
            return ((lo+hi)/2-start)/(end-start)*2
        }
        for(hz in listOf(60,90,120,144)) {
            val pair=LiquidPair().apply {begin(0.0,true)}
            var broken=false;var previous=1f;var atBreak=0f;var after=0f;var count=0
            for(i in 0..hz*2) {
                val f=pair.sample(i.toDouble()/hz,a,b(16f),LiquidSettings(),.65f,.26f)
                if(f.phase==LiquidPhase.PINCH_OFF) {broken=true;atBreak=fraction(f)}
                if(broken) {
                    val reach=fraction(f)
                    assertTrue("actual tip grew at $hz Hz: $previous->$reach",reach<=previous+.005f)
                    previous=reach
                    if(count++==hz/10) after=reach
                }
            }
            assertTrue(broken)
            assertTrue("visible tip must retract over 100ms: $atBreak->$after",after<atBreak*.5f)
            assertTrue(previous<.001f)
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
