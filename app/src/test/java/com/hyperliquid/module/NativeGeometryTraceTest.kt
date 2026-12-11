package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

/** Native bounds sampled on duchamp in 0.5.10, with main response 0.8013889 s. */
class NativeGeometryTraceTest {
    private val snapshots=listOf(
            floatArrayOf(0f,570f,20f,649f,98f,436f,9f,813f,115f),
            floatArrayOf(.0663f,544f,18f,668f,100f,508f,9f,838f,115f),
            floatArrayOf(.1334f,500f,15f,701f,105f,598f,9f,869f,115f),
            floatArrayOf(.1993f,454f,12f,736f,109f,680f,9f,895f,115f),
            floatArrayOf(.2656f,414f,10f,765f,112f,744f,9f,914f,115f),
            floatArrayOf(.3323f,385f,9f,787f,114f,788f,9f,926f,115f),
            floatArrayOf(.3983f,365f,9f,802f,115f,815f,9f,932f,115f),
            floatArrayOf(.4648f,355f,9f,810f,115f,829f,9f,934f,115f),
            floatArrayOf(.5318f,350f,9f,813f,115f,835f,9f,934f,115f),
            floatArrayOf(.5978f,349f,9f,814f,115f,836f,9f,933f,115f),
            floatArrayOf(.9f,361f,9f,806f,115f,824f,9f,930f,115f),
        )
    private fun shapesAt(time: Float): Pair<LiquidSdf.Shape,LiquidSdf.Shape> {
        val index=snapshots.indexOfLast {it[0]<=time}.coerceAtLeast(0)
        val a=snapshots[index];val b=snapshots[minOf(index+1,snapshots.lastIndex)]
        val fraction=if(b[0]==a[0]) 0f else ((time-a[0])/(b[0]-a[0])).coerceIn(0f,1f)
        fun shape(offset:Int): LiquidSdf.Shape {
            fun value(i:Int)=a[i]+(b[i]-a[i])*fraction
            return LiquidSdf.Shape((value(offset)+value(offset+2))/2,(value(offset+1)+value(offset+3))/2,
                value(offset+2)-value(offset),value(offset+3)-value(offset+1))
        }
        return shape(1) to shape(5)
    }

    @Test fun durationChangesTheVisibleConnectionInRecordedNativeMotionWithoutAThinTailPause() {
        fun run(response: Float): Double {
            val pair=LiquidPair().apply {begin(0.0,true)}
            var start=Double.NaN;var pinch=Double.NaN
            var previous=Float.NaN;var flat=0;var longestFlat=0;var narrowing=false
            for(i in 0..960) {
                val t=i/120.0
                val (a,b)=shapesAt(t.toFloat())
                val f=pair.sample(t,a,b,LiquidSettings(),response*(.8013889f/.42f),response)
                if(LiquidSdf.surfaceGap(a,b)>0f && f.thickness>1f && start.isNaN()) start=t
                if(!start.isNaN() && f.thickness>20f && kotlin.math.abs(f.thickness-previous)<.03f) flat++ else flat=0
                if(narrowing && f.phase==LiquidPhase.NECKING)
                    assertTrue("actual neck must keep narrowing: $previous -> ${f.thickness}",f.thickness<=previous+.15f)
                narrowing=f.phase==LiquidPhase.NECKING
                longestFlat=maxOf(longestFlat,flat);previous=f.thickness
                if(f.phase==LiquidPhase.PINCH_OFF && pinch.isNaN()) pinch=t
            }
            assertTrue("bridge must form on captured native geometry",start.isFinite() && pinch.isFinite())
            assertTrue("visible contour must not sit against a hard width clamp: response=$response flat=${longestFlat/120.0}s",longestFlat/120.0<.12)
            return pinch-start
        }
        val short=run(.2f);val middle=run(.65f);val long=run(1.5f)
        println("Native trace connected durations: 0.2=$short 0.65=$middle 1.5=$long")
        assertTrue("longer duration must visibly extend the connection",long>short*2 && middle>short)
    }
}
