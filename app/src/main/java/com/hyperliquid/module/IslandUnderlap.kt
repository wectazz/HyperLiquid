package com.hyperliquid.module

import android.graphics.Matrix
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.view.View
import java.util.WeakHashMap

/** Mask the existing secondary render node behind the native primary, without delaying its alpha. */
internal class IslandUnderlap(private val error:(Throwable)->Unit) {
    private class Entry(val originalZ:Float,var forcedZ:Float,val shader:RuntimeShader,var pose:List<Float>?=null)
    private val owned=WeakHashMap<View,Entry>()
    private var failures=0
    fun update(primary:View?,main:BridgeGeometry.Bounds?,secondaries:List<Pair<View,BridgeGeometry.Bounds>>) {
        val keep=HashSet<View>()
        if(primary!=null && main!=null && failures<3) for((root,bounds) in secondaries) {
            if(!BridgeGeometry.overlaps(main,bounds)) continue
            runCatching {
                val entry=owned.getOrPut(root) {Entry(root.z,primary.z-1f,RuntimeShader(SOURCE))}
                val matrix=FloatArray(9);root.matrix.getValues(matrix)
                val pose=listOf(main.cx,main.cy,main.width/2,main.height/2,
                    matrix[Matrix.MSCALE_X],matrix[Matrix.MSKEW_X],matrix[Matrix.MSKEW_Y],matrix[Matrix.MSCALE_Y],
                    root.left+matrix[Matrix.MTRANS_X],root.top+matrix[Matrix.MTRANS_Y])
                entry.forcedZ=primary.z-1f
                root.z=entry.forcedZ
                if(entry.pose!=pose) {
                    entry.shader.setFloatUniform("occluder",pose[0],pose[1],pose[2],pose[3])
                    entry.shader.setFloatUniform("linear",pose[4],pose[5],pose[6],pose[7])
                    entry.shader.setFloatUniform("offset",pose[8],pose[9])
                    root.setRenderEffect(RenderEffect.createRuntimeShaderEffect(entry.shader,"content"))
                    entry.pose=pose
                }
                keep.add(root)
            }.onFailure {failures++;error(it)}
        }
        for(root in owned.keys.toList()) if(root !in keep) {
            val entry=owned.remove(root) ?: continue
            // The supported native BackgroundView has no own RenderEffect; remove only our mask.
            root.setRenderEffect(null)
            if(root.z==entry.forcedZ) root.z=entry.originalZ
        }
    }
    companion object {
        private const val SOURCE="""
            uniform shader content;
            uniform float4 occluder;
            uniform float4 linear;
            uniform float2 offset;
            half4 main(float2 p) {
                float2 world=float2(dot(linear.xy,p),dot(linear.zw,p))+offset;
                float r=min(occluder.z,occluder.w);
                float2 q=abs(world-occluder.xy)-occluder.zw+r;
                float d=length(max(q,0.0))+min(max(q.x,q.y),0.0)-r;
                return content.eval(p)*half(smoothstep(-0.7,0.7,d));
            }
        """
    }
}
