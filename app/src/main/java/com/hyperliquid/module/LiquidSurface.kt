package com.hyperliquid.module

import android.graphics.*
import kotlin.math.*

/** A single silhouette pass inside the existing SystemUI window. */
class LiquidSurface {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private var shader: RuntimeShader? = null
    private var shaderFailed = false
    private val fallback = SdfContour()
    var backend = "not drawn"; private set

    fun draw(canvas: Canvas, frame: LiquidPair.Frame, fillA: Int = Color.BLACK, fillB: Int = Color.BLACK,
        stroke: Int = Color.TRANSPARENT, strokeWidth: Float = 0f, camera: LiquidSdf.Shape? = null) {
        val a = frame.a; val b = frame.b
        val pad = max(frame.smoothing / 4f, max(abs(a.tip), abs(b.tip))) + strokeWidth + 3f
        rect.set(min(a.x-a.width/2,b.x-b.width/2)-pad, min(a.y-a.height/2,b.y-b.height/2)-pad,
            max(a.x+a.width/2,b.x+b.width/2)+pad, max(a.y+a.height/2,b.y+b.height/2)+pad)
        if (camera != null) rect.union(camera.x-camera.width/2,camera.y-camera.height/2,
            camera.x+camera.width/2,camera.y+camera.height/2)
        if (canvas.isHardwareAccelerated && !shaderFailed) {
            val drawn = runCatching {
                val s = shader ?: RuntimeShader(SOURCE).also { shader = it }
                fun shape(name: String, value: LiquidSdf.Shape) {
                    s.setFloatUniform(name, value.x,value.y,value.width/2f,value.height/2f)
                    s.setFloatUniform(name+"Extra", value.radius,value.tip,value.facing)
                }
                shape("a",a); shape("b",b)
                s.setFloatUniform("k",frame.smoothing)
                s.setFloatUniform("rim",strokeWidth)
                s.setColorUniform("fillA",fillA); s.setColorUniform("fillB",fillB); s.setColorUniform("edge",stroke)
                s.setFloatUniform("cutout",camera?.x ?: 0f,camera?.y ?: 0f,
                    camera?.width?.div(2f) ?: 0f,camera?.height?.div(2f) ?: 0f)
                paint.shader=s; paint.alpha=255; paint.style=Paint.Style.FILL
                canvas.drawRect(rect,paint)
                backend="AGSL"
            }.onFailure { android.util.Log.w("HyperLiquid", "AGSL failed; using cached SDF contour", it) }.isSuccess
            paint.shader=null
            if (drawn) return
            shaderFailed=true
        }
        // Same scalar field; marching squares reconstructs all loops, including pinch-off.
        fallback.build(path,rect,2f) { x,y ->
            LiquidSdf.rasterDistance(a,b,frame.smoothing,x,y,camera)
        }
        paint.shader=LinearGradient(a.x,a.y,b.x,b.y,fillA,fillB,Shader.TileMode.CLAMP)
        paint.alpha=255; paint.style=Paint.Style.FILL; canvas.drawPath(path,paint); paint.shader=null
        if (strokeWidth>0f && Color.alpha(stroke)>0) {
            val save=canvas.save();canvas.clipPath(path)
            paint.color=stroke;paint.style=Paint.Style.STROKE;paint.strokeWidth=2*strokeWidth;canvas.drawPath(path,paint)
            canvas.restoreToCount(save)
        }
        backend="Canvas SDF contour"
    }

    companion object {
        // CPU LiquidSdf.distance and this function deliberately use the same local field.
        val SOURCE = """
            uniform float4 a; uniform float3 aExtra;
            uniform float4 b; uniform float3 bExtra;
            uniform float4 cutout;
            uniform float k; uniform float rim;
            layout(color) uniform half4 fillA;
            layout(color) uniform half4 fillB;
            layout(color) uniform half4 edge;
            float sd(float2 p, float4 s, float3 e) {
                float2 v=p-s.xy;
                float lobe=e.y*exp(-4.0*(v.y/s.w)*(v.y/s.w))*clamp(v.x*e.z/s.z,0.0,1.0);
                v.x-=e.z*lobe;
                float r=clamp(e.x,0.0,min(s.z,s.w));
                float2 q=abs(v)-s.zw+r;
                return length(max(q,0.0))+min(max(q.x,q.y),0.0)-r;
            }
            float field(float2 p) {
                float da=sd(p,a,aExtra); float db=sd(p,b,bExtra);
                float h=k>0.00001 ? clamp(0.5+0.5*(db-da)/k,0.0,1.0) : (da<db ? 1.0 : 0.0);
                float d=mix(db,da,h)-k*h*(1.0-h);
                if (cutout.z>0.0) d=min(d,sd(p,cutout,float3(min(cutout.z,cutout.w),0.0,1.0)));
                return d;
            }
            half4 main(float2 p) {
                float da=sd(p,a,aExtra); float db=sd(p,b,bExtra);
                float h=k>0.00001 ? clamp(0.5+0.5*(db-da)/k,0.0,1.0) : (da<db ? 1.0 : 0.0);
                float d=mix(db,da,h)-k*h*(1.0-h);
                if (cutout.z>0.0) { d=min(d,sd(p,cutout,float3(min(cutout.z,cutout.w),0.0,1.0))); }
                if (abs(d)<4.0) {
                    float dx=field(p+float2(0.5,0.0))-field(p-float2(0.5,0.0));
                    float dy=field(p+float2(0.0,0.5))-field(p-float2(0.0,0.5));
                    d/=max(length(float2(dx,dy)),0.001);
                }
                half4 color=mix(fillB,fillA,half(h));
                half boundary=half(smoothstep(-rim-0.7,-rim+0.7,d));
                half4 c=mix(color,half4(edge.rgb,1.0),boundary*edge.a);
                half coverage=half(1.0-smoothstep(-0.7,0.7,d));
                return half4(c.rgb*c.a,c.a)*coverage;
            }
        """.trimIndent()
    }
}

/** Cached grid and edge graph: no per-cell Path, Point or HashMap allocation. */
internal class SdfContour {
    private var values=FloatArray(0)
    private var px=FloatArray(0); private var py=FloatArray(0)
    private var first=IntArray(0); private var second=IntArray(0)
    private var seen=BooleanArray(0); private var loop=IntArray(0)
    fun build(path: Path, bounds: RectF, step: Float, distance: (Float,Float)->Float) {
        val nx=ceil(bounds.width()/step).toInt()+1; val ny=ceil(bounds.height()/step).toInt()+1
        val count=nx*ny; val edges=count*2
        if (values.size<count) values=FloatArray(count)
        if (px.size<edges) {
            px=FloatArray(edges);py=FloatArray(edges);first=IntArray(edges);second=IntArray(edges)
            seen=BooleanArray(edges);loop=IntArray(edges)
        }
        java.util.Arrays.fill(first,0,edges,-1);java.util.Arrays.fill(second,0,edges,-1)
        java.util.Arrays.fill(seen,0,edges,false)
        for (y in 0 until ny) for (x in 0 until nx) values[y*nx+x]=distance(bounds.left+x*step,bounds.top+y*step)
        fun edge(id: Int, x1: Int,y1: Int,x2: Int,y2: Int): Int {
            val v1=values[y1*nx+x1];val v2=values[y2*nx+x2]
            if ((v1<0)==(v2<0)) return -1
            val t=(v1/(v1-v2)).coerceIn(0f,1f)
            px[id]=bounds.left+(x1+(x2-x1)*t)*step
            py[id]=bounds.top+(y1+(y2-y1)*t)*step
            return id
        }
        fun connect(a: Int,b: Int) {
            if (first[a]<0) first[a]=b else second[a]=b
            if (first[b]<0) first[b]=a else second[b]=a
        }
        for (y in 0 until ny-1) for (x in 0 until nx-1) {
            val top=edge((y*nx+x)*2,x,y,x+1,y)
            val right=edge((y*nx+x+1)*2+1,x+1,y,x+1,y+1)
            val bottom=edge(((y+1)*nx+x)*2,x,y+1,x+1,y+1)
            val left=edge((y*nx+x)*2+1,x,y,x,y+1)
            if (top>=0 && right>=0 && bottom>=0 && left>=0) {
                val center=distance(bounds.left+(x+.5f)*step,bounds.top+(y+.5f)*step)
                if ((center<0)==(values[y*nx+x]<0)) {connect(top,right);connect(bottom,left)}
                else {connect(top,left);connect(right,bottom)}
            } else {
                var previous=-1
                for (i in 0..3) {
                    val id=when(i) {0->top;1->right;2->bottom;else->left}
                    if (id<0) continue
                    if (previous<0) previous=id else {connect(previous,id);previous=-1}
                }
            }
        }
        path.rewind()
        for (start in 0 until edges) if (first[start]>=0 && !seen[start]) {
            var id=start;var previous=-1;var length=0
            while (!seen[id] && length<edges) {
                seen[id]=true;loop[length++]=id
                val next=if (first[id]!=previous) first[id] else second[id]
                previous=id
                if (next<0) break
                id=next
            }
            if (length<3) continue
            path.moveTo(px[loop[0]],py[loop[0]])
            // Catmull-Rom -> cubic Bezier, with small bounded handles on sampled SDF.
            for (i in 0 until length) {
                val p0=loop[(i+length-1)%length]; val p1=loop[i]
                val p2=loop[(i+1)%length];val p3=loop[(i+2)%length]
                path.cubicTo(px[p1]+(px[p2]-px[p0])/6f,py[p1]+(py[p2]-py[p0])/6f,
                    px[p2]-(px[p3]-px[p1])/6f,py[p2]-(py[p3]-py[p1])/6f,px[p2],py[p2])
            }
            path.close()
        }
    }
}
