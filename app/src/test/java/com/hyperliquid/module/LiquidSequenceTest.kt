package com.hyperliquid.module

import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** Export actual kernel results for offline inspection, not interpolated reference frames. */
class LiquidSequenceTest {
    @Test fun exportSplitAndMergeFrames() {
        val directory=File("build/reports/liquid-validation").apply {mkdirs()}
        File(directory,"frames.csv").printWriter().use { out ->
            out.println("scenario,time,ax,ay,aw,ah,ar,atip,bx,by,bw,bh,br,btip,k,neck,phase")
            for (split in listOf(true,false)) {
                val gap=Spring(if(split) -.08 else .24)
                gap.configure(SpringParameters.durationBounce(.42,.28))
                gap.retarget(if(split) .16 else -.12)
                val pair=LiquidPair().apply {begin(0.0,split)}
                repeat(145) { i ->
                    val t=i/120.0
                    if(i>0) gap.step(1.0/120)
                    val a=LiquidSdf.Shape(200f,90f,280f,100f)
                    val b=LiquidSdf.Shape(390f+gap.x.toFloat()*100,90f,100f,100f)
                    val f=pair.sample(t,a,b,LiquidSettings(),.65f)
                    assertTrue(f.a.valid() && f.b.valid() && f.smoothing.isFinite())
                    out.println(listOf(if(split) "split" else "merge",t,
                        f.a.x,f.a.y,f.a.width,f.a.height,f.a.radius,f.a.tip,
                        f.b.x,f.b.y,f.b.width,f.b.height,f.b.radius,f.b.tip,f.smoothing,f.thickness,f.phase).joinToString(","))
                }
            }
        }
    }
}
