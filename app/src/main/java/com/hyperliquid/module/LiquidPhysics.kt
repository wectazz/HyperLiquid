package com.hyperliquid.module

import kotlin.math.*

/** Values are normalized by the smaller activity's height; seconds are explicit. */
data class LiquidSettings(
    val split: Boolean = true, val merge: Boolean = true,
    val thickness: Float = .48f, val length: Float = .65f, val curvature: Float = 1.4f,
    val pinch: Float = 1f, val tension: Float = 1f, val viscosity: Float = .65f,
    val attraction: Float = .35f, val recoil: Float = .35f,
    val duration: Float = .42f, val bounce: Float = .28f,
    val impact: Float = .3f, val momentum: Float = .35f, val contentInertia: Float = 0f,
    val squash: Float = .3f, val maxStretch: Float = .12f,
    val mergeThreshold: Float = .08f, val splitThreshold: Float = .24f,
) {
    fun preferenceValues() = mapOf(
        "liquid_thickness" to thickness,
        "liquid_length" to length,
        "liquid_curvature" to curvature,
        "liquid_pinch" to pinch,
        "liquid_tension" to tension,
        "liquid_viscosity" to viscosity,
        "liquid_attraction" to attraction,
        "liquid_recoil" to recoil,
        "liquid_duration" to duration,
        "liquid_bounce" to bounce,
        "liquid_impact" to impact,
        "liquid_momentum" to momentum,
        "liquid_contentInertia" to contentInertia,
        "liquid_squash" to squash,
        "liquid_maxStretch" to maxStretch,
        "liquid_mergeThreshold" to mergeThreshold,
        "liquid_splitThreshold" to splitThreshold,
    )

    companion object {
        data class Knob(val key: String, val low: Float, val high: Float, val default: Float)
        val knobs = listOf(
            Knob("thickness", .1f, 1.2f, .48f), Knob("length", .25f, 1.2f, .65f),
            Knob("curvature", .6f, 3f, 1.4f), Knob("pinch", .4f, 2f, 1f),
            Knob("tension", .3f, 2f, 1f), Knob("viscosity", .1f, 1.5f, .65f),
            Knob("attraction", 0f, 1f, .35f), Knob("recoil", 0f, 1f, .35f),
            Knob("duration", .2f, .8f, .42f), Knob("bounce", 0f, .5f, .28f),
            Knob("impact", 0f, 1f, .3f), Knob("momentum", 0f, 1f, .35f),
            Knob("contentInertia", 0f, .4f, 0f), Knob("squash", 0f, 1f, .3f),
            Knob("maxStretch", .02f, .2f, .12f),
            Knob("mergeThreshold", .01f, .2f, .08f), Knob("splitThreshold", .22f, .6f, .24f),
        )
        fun read(get: (String, Float) -> Float, boolean: (String, Boolean) -> Boolean): LiquidSettings {
            val v = knobs.associate { knob -> knob.key to get("liquid_" + knob.key, knob.default)
                .let { if (it.isFinite()) it.coerceIn(knob.low, knob.high) else knob.default } }
            return LiquidSettings(boolean("liquid_split", true), boolean("liquid_merge", true),
                v.getValue("thickness"), v.getValue("length"), v.getValue("curvature"), v.getValue("pinch"),
                v.getValue("tension"), v.getValue("viscosity"), v.getValue("attraction"), v.getValue("recoil"),
                v.getValue("duration"), v.getValue("bounce"), v.getValue("impact"), v.getValue("momentum"),
                v.getValue("contentInertia"), v.getValue("squash"), v.getValue("maxStretch"),
                v.getValue("mergeThreshold"), v.getValue("splitThreshold"))
        }
    }
}

object LiquidSdf {
    data class Shape(val x: Float, val y: Float, val width: Float, val height: Float,
        val radius: Float = min(width, height) / 2f, val tip: Float = 0f, val facing: Float = 1f) {
        fun valid() = x.isFinite() && y.isFinite() && width.isFinite() && height.isFinite() &&
            radius.isFinite() && tip.isFinite() && width > 1f && height > 1f
    }
    fun circle(x: Float, y: Float, radius: Float) = hypot(x, y) - radius
    fun ellipse(x: Float, y: Float, rx: Float, ry: Float): Float {
        val k0 = hypot(x / rx, y / ry)
        val k1 = hypot(x / (rx * rx), y / (ry * ry))
        return if (k1 < 1e-6f) -min(rx, ry) else k0 * (k0 - 1f) / k1
    }
    fun capsule(x: Float, y: Float, halfSegment: Float, radius: Float) =
        hypot(x - x.coerceIn(-halfSegment, halfSegment), y) - radius
    fun distance(s: Shape, x: Float, y: Float): Float {
        val py = y - s.y
        // A bounded local displacement of the facing end, not a scale of native text.
        val lobe = s.tip * exp(-4f * (py / (s.height * .5f)).pow(2)) *
            ((x - s.x) * s.facing / (s.width * .5f)).coerceIn(0f, 1f)
        val px = abs(x - s.x - s.facing * lobe)
        val r = s.radius.coerceIn(0f, min(s.width, s.height) / 2f)
        val qx = px - s.width / 2f + r; val qy = abs(py) - s.height / 2f + r
        return hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - r
    }
    fun union(a: Float, b: Float, k: Float): Float {
        if (k <= 1e-5f) return min(a, b)
        val h = (.5f + .5f * (b - a) / k).coerceIn(0f, 1f)
        return b + (a - b) * h - k * h * (1f - h)
    }
    fun distance(a: Shape, b: Shape, k: Float, x: Float, y: Float) =
        union(distance(a, x, y), distance(b, x, y), k)
    /** Convert the implicit union field to local pixel distance near its zero contour. */
    fun rasterDistance(a:Shape,b:Shape,k:Float,x:Float,y:Float,camera:Shape?=null):Float {
        fun field(px:Float,py:Float):Float {
            val d=distance(a,b,k,px,py)
            return if(camera==null) d else min(d,distance(camera,px,py))
        }
        val d=field(x,y)
        if(abs(d)>4f) return d
        val dx=field(x+.5f,y)-field(x-.5f,y)
        val dy=field(x,y+.5f)-field(x,y-.5f)
        return d/max(hypot(dx,dy),.001f)
    }
    fun surfaceGap(a: Shape, b: Shape) = hypot(
        max(0f, abs(b.x - a.x) - (a.width + b.width) / 2f),
        max(0f, abs(b.y - a.y) - (a.height + b.height) / 2f))
    fun overlapSmoothing(a:Shape,b:Shape):Float {
        val depth=((a.width+b.width)/2-abs(a.x-b.x))/min(a.width,b.width)
        if(depth<=0f || depth>=1f) return 0f
        return min(a.height,b.height)*.25f*sin(PI.toFloat()*depth)
    }

    /** Invert visible detached-tip reach, rather than fading pressure through its saddle. */
    fun detachedSmoothing(a:Shape,b:Shape,remaining:Float):Float {
        if(remaining<=.0001f) return 0f
        val y=(a.y+b.y)/2f
        var lo=a.x;var hi=a.x+a.width/2+abs(a.tip)+2f
        repeat(20) {val x=(lo+hi)/2;if(distance(a,x,y)<0f) lo=x else hi=x}
        val endA=(lo+hi)/2
        lo=b.x-b.width/2-abs(b.tip)-2f;hi=b.x
        repeat(20) {val x=(lo+hi)/2;if(distance(b,x,y)>0f) lo=x else hi=x}
        val endB=(lo+hi)/2
        if(endB<=endA) return 0f
        val reach=(endB-endA)*.5f*remaining.coerceIn(0f,1f)
        fun required(x:Float):Float {
            val da=distance(a,x,y).coerceAtLeast(0f);val db=distance(b,x,y).coerceAtLeast(0f)
            return da+db+2*sqrt(da*db)
        }
        return min(required(endA+reach),required(endB-reach))
    }

    /** Bounded pressure with a nonzero derivative, instead of a flat min(k, maxK). */
    fun limitSmoothing(k: Float, saddle: Float, maximum: Float): Float {
        if(k<=0f) return 0f
        val excess=k-saddle
        if(excess<=0f) return k
        val room=(maximum-saddle).coerceAtLeast(0f)
        return if(room<=1e-5f) min(k,maximum) else saddle+excess*room/(excess+room)
    }

    /** Solve the zero contour at the desired half-neck height (k is not thickness). */
    fun smoothing(a: Shape, b: Shape, thickness: Float): Float {
        if (thickness < 0f) {
            // Continue below the topological saddle: detached tips retract without a k->0 jump.
            return smoothing(a,b,0f)*exp(24f*thickness/min(a.height,b.height))
        }
        val x = ((a.x + a.width / 2f) + (b.x - b.width / 2f)) / 2f
        val y = (a.y + b.y) / 2f + thickness / 2f
        val da = distance(a, x, y); val db = distance(b, x, y)
        if (min(da, db) <= 0f) return 0f
        var low = 0f; var high = 8f * (max(da, db) + thickness)
        repeat(22) {
            val mid = (low + high) / 2f
            if (union(da, db, mid) > 0) low = mid else high = mid
        }
        return (low + high) / 2f
    }
}

enum class LiquidPhase { MERGED, STRETCHING, NECKING, PINCH_OFF, SEPARATED, ATTRACTING, FUSING, SETTLING }

/** One scene per native pair. Native controllers own activity identities and targets. */
class LiquidPair {
    data class Frame(val a: LiquidSdf.Shape,val b: LiquidSdf.Shape,val smoothing: Float,
        val thickness: Float,val phase: LiquidPhase,val active: Boolean,val residual: Float=0f)
    var phase=LiquidPhase.SEPARATED;private set
    companion object {
        const val TRANSITION_RESPONSE=.65f
        const val NECK_RESPONSE=.18f
        const val PAIR_WAIT_SECONDS=2.6
    }
    private val unionSpring=Spring()
    private val tipRetraction=Spring(1.0)
    private var neckOrigin=0.0
    private var neckStarted=0.0
    private var neckVelocity=0.0
    private fun neckWidth(time:Double)=neckOrigin+neckVelocity*(time-neckStarted)
    private var neckActive=false
    private val tip=Spring()
    private val handoff=Spring(1.0)
    private var radiusA: Spring?=null
    private var radiusB: Spring?=null
    private var lastTime=Double.NaN
    private var start=Double.NEGATIVE_INFINITY
    private var previousGap=Float.NaN
    private var separating=true
    private var manualMerge=false
    val isManualMerge get()=manualMerge && !separating
    private var broken=false
    private var joined=false
    private var started=false
    private var impulsePending=false
    private var peakGap=0f

    fun motionTrace()="pressure=${unionSpring.x} pressureVelocity=${unionSpring.velocity} width=${if(neckActive) neckWidth(lastTime) else null} widthVelocity=$neckVelocity neckActive=$neckActive broken=$broken handoff=${handoff.x} tipRemaining=${tipRetraction.x}"

    fun begin(time: Double,separating: Boolean,connectMerge:Boolean=false) {
        require(time.isFinite())
        if(!lastTime.isNaN()) {
            val dt=(time-lastTime).coerceAtLeast(0.0)
            unionSpring.step(dt);tipRetraction.step(dt);tip.step(dt);handoff.step(dt)
            radiusA?.step(dt);radiusB?.step(dt);lastTime=time
        }
        // The first draw happens after the commit, not necessarily at t=0.
        lastTime=time
        neckActive=neckActive && separating && neckWidth(time)>0
        start=time;this.separating=separating;manualMerge=connectMerge && !separating;broken=false;joined=false;started=false
        impulsePending=true;peakGap=0f;handoff.retarget(1.0);tipRetraction.retarget(1.0)
        phase=if(separating) LiquidPhase.STRETCHING else LiquidPhase.ATTRACTING
    }

    fun sample(time: Double,left: LiquidSdf.Shape,right: LiquidSdf.Shape,
        settings: LiquidSettings,lifetime: Float,neckResponse: Float=lifetime): Frame {
        require(time.isFinite() && left.valid() && right.valid())
        val dt=if(lastTime.isNaN()) 0.0 else (time-lastTime).coerceAtLeast(0.0)
        lastTime=time
        val unit=min(left.height,right.height)
        val gap=LiquidSdf.surfaceGap(left,right)/unit
        val speed=if(previousGap.isNaN() || dt<=0) 0f else ((gap-previousGap)/dt).toFloat().coerceIn(-12f,12f)
        previousGap=gap
        val age=time-start
        val permitted=if(separating) settings.split else settings.merge
        val active=permitted && age.isFinite() && age>=0 && abs(left.y-right.y)<unit*.4f && gap<settings.length*1.8f
        if(active && !started) {started=true;joined=joined || (separating && (neckActive || gap<=settings.splitThreshold))}
        if(active && impulsePending && abs(speed)>.05f) {
            tip.impulse((abs(speed).coerceAtMost(3f)*settings.momentum*settings.impact).toDouble());impulsePending=false
        }
        peakGap=max(peakGap,gap)
        val u=((if(separating) peakGap else gap)/settings.length).coerceIn(0f,1f)
        val smooth=u*u*(3f-2f*u)
        var target=settings.thickness*(1f-smooth).pow(settings.curvature*settings.pinch)
        if(!separating) {
            // Released merge should join approaching ends, not pop across the idle slot gap.
            val joinGap=if(manualMerge) (settings.mergeThreshold+.08f).coerceAtMost(settings.length) else settings.mergeThreshold
            if(gap<=joinGap && (!manualMerge || age>=.012)) joined=true
            target*=if(joined) 1f+settings.attraction*(1f-u)*.25f else 0f
        } else if(neckActive || !joined || age>lifetime) target=0f
        if(!active || broken) target=0f
        tip.configure(SpringParameters.durationBounce(.34/sqrt(settings.tension.toDouble()),.25*settings.recoil))
        tip.retarget(if(broken || !active) 0.0 else (target*settings.attraction*settings.tension).toDouble());tip.step(dt)
        val deformation=(tip.x.toFloat()*.1f).coerceIn(-settings.maxStretch,settings.maxStretch)
        fun radius(s: Spring?,goal: Float): Spring=(s ?: Spring(goal.toDouble())).also {
            it.configure(SpringParameters.durationBounce(settings.duration*.75,settings.bounce*.5))
            it.retarget(goal.toDouble());it.step(dt)
        }
        radiusA=radius(radiusA,left.radius);radiusB=radius(radiusB,right.radius)
        fun shape(native: LiquidSdf.Shape,facing: Float,radius: Float): LiquidSdf.Shape {
            val stretch=1f+deformation*settings.squash
            return native.copy(width=native.width*stretch,height=native.height/stretch,
                radius=radius.coerceIn(0f,min(native.width*stretch,native.height/stretch)/2f),tip=deformation*unit,facing=facing)
        }
        val deformedA=shape(left,1f,radiusA!!.x.toFloat());val deformedB=shape(right,-1f,radiusB!!.x.toFloat())
        val formationTarget=if(target<=0f || !joined) 0f else LiquidSdf.smoothing(deformedA,deformedB,target*unit)/unit
        val formationResponse=(.035+.015*settings.viscosity)*(min(lifetime,.65f)/.65f)/sqrt(settings.tension.toDouble())
        unionSpring.configure(SpringParameters.durationBounce(formationResponse,.04))
        unionSpring.retarget(formationTarget.toDouble());unionSpring.step(dt)
        val maximum=LiquidSdf.smoothing(deformedA,deformedB,settings.thickness*unit)
        val saddle=forNeckWidth(deformedA,deformedB,0f)
        var rawK=if(!active || !joined) 0f else LiquidSdf.limitSmoothing(
            unionSpring.x.toFloat().coerceIn(0f,4f)*unit,saddle,maximum)
        if(active && manualMerge && joined) rawK=max(rawK,LiquidSdf.overlapSmoothing(deformedA,deformedB))
        val formationWidth=neckThickness(deformedA,deformedB,rawK)
        val connectedDuration=neckResponse*(.8+.3*settings.viscosity)/sqrt(settings.tension.toDouble())
        if(separating && active && !neckActive && gap>0f && target>0f && formationWidth>=max(1f,target*unit*.6f)) {
            neckOrigin=formationWidth.toDouble()
            // Exact constant-speed width governor; native motion/pressure/tips remain physical springs.
            neckStarted=time
            neckVelocity=-neckOrigin/connectedDuration
            neckActive=true
            tip.impulse(unionSpring.velocity*settings.momentum*settings.impact)
        }
        // Continue the same signed trajectory below zero: clamping here parked detached tips
        // at the saddle until a separate critically damped handoff started moving.
        if(neckActive && active && joined) rawK=forNeckWidth(deformedA,deformedB,neckWidth(time).toFloat())
        val rawWidth=neckThickness(deformedA,deformedB,rawK)
        val didPinch=separating && neckActive && !broken && neckWidth(time)<=.1 && rawWidth<=.1f
        if(didPinch) {broken=true;tip.impulse((-settings.recoil*settings.pinch*.7).toDouble())}
        tipRetraction.configure(SpringParameters.durationBounce(.14*(.8+.3*settings.viscosity)/sqrt(settings.tension.toDouble()),0.0))
        val retireTarget=if(!broken) 1.0 else if(tipRetraction.x<.2 || tipRetraction.target<0.0) -.08 else 0.0
        // Continue just inside the original fill instead of asymptotically parking on its edge.
        tipRetraction.retarget(retireTarget);tipRetraction.step(dt)
        phase=when {
            didPinch -> LiquidPhase.PINCH_OFF
            broken -> if(tip.resting()) LiquidPhase.SEPARATED else LiquidPhase.SETTLING
            separating -> if(neckActive) LiquidPhase.NECKING else LiquidPhase.STRETCHING
            gap<=settings.mergeThreshold -> if(unionSpring.resting()) LiquidPhase.MERGED else LiquidPhase.FUSING
            else -> LiquidPhase.ATTRACTING
        }
        val retiring=broken || !active || (!separating && age>lifetime*.85) || (!neckActive && age>lifetime)
        handoff.configure(SpringParameters.durationBounce(.30*(.8+.3*settings.viscosity)/sqrt(settings.tension.toDouble()),0.0))
        handoff.retarget(if(retiring) 0.0 else 1.0);handoff.step(dt)
        // A new released merge must not inherit the previous split's invisible handoff tail.
        val weight=if(manualMerge && active && !retiring) 1f else handoff.x.toFloat().coerceIn(0f,1f)
        fun restore(native: LiquidSdf.Shape,liquid: LiquidSdf.Shape): LiquidSdf.Shape {
            val width=native.width+(liquid.width-native.width)*weight
            return liquid.copy(width=width,height=native.width*native.height/width,
                radius=native.radius+(liquid.radius-native.radius)*weight,tip=liquid.tip*weight)
        }
        val a=restore(left,deformedA);val b=restore(right,deformedB)
        // After pinch-off, control the visible endpoint itself. Multiplying signed pressure
        // by handoff again made the tips vanish within a few frames despite a live scene.
        val k=if(broken) min(LiquidSdf.detachedSmoothing(a,b,tipRetraction.x.toFloat()),forNeckWidth(a,b,0f)*.999f)
            else rawK*weight
        val thickness=if(broken || !active) 0f else neckThickness(a,b,k)
        fun error(native: LiquidSdf.Shape,liquid: LiquidSdf.Shape)=
            max(abs(native.width-liquid.width),abs(native.height-liquid.height))/2f+abs(native.radius-liquid.radius)+abs(liquid.tip)
        val residual=max(error(left,a),error(right,b))+k/4f
        val finished=retiring && residual<.03f && abs(handoff.velocity)<.001
        return if(finished) Frame(left,right,0f,0f,if(separating) LiquidPhase.SEPARATED else LiquidPhase.MERGED,false,residual)
            else Frame(a,b,k,thickness,phase,active,residual)
    }

    /** Invert the actual neck, including unequal capsule ends; midpoint k is insufficient. */
    private fun forNeckWidth(a: LiquidSdf.Shape,b: LiquidSdf.Shape,width: Float): Float {
        if(width<0f) return forNeckWidth(a,b,0f)*exp(12f*width/min(a.height,b.height))
        if(abs(a.y-b.y)<.0001f) {
            var lo=a.x+a.width/2-min(a.width,a.height)/2
            var hi=b.x-b.width/2+min(b.width,b.height)/2
            val y=a.y+width/2
            fun required(x: Float): Float {
                val da=LiquidSdf.distance(a,x,y);val db=LiquidSdf.distance(b,x,y)
                return if(min(da,db)<=0f) min(da,db) else da+db+2*sqrt(da*db)
            }
            repeat(22) {
                val x1=lo+(hi-lo)/3;val x2=hi-(hi-lo)/3
                if(required(x1)<required(x2)) lo=x1 else hi=x2
            }
            return max(0f,required((lo+hi)/2))
        }
        if(neckThickness(a,b,0f)>=width && width>0f) return 0f
        var lo=0f;var hi=max(LiquidSdf.smoothing(a,b,width)*2,min(a.height,b.height)*2)
        repeat(20) {
            val k=(lo+hi)/2
            if(neckThickness(a,b,k)<max(.001f,width)) lo=k else hi=k
        }
        return (lo+hi)/2
    }

    /** Sample the narrowest cross-section, rather than reporting a hidden spring target. */
    private fun neckThickness(a: LiquidSdf.Shape,b: LiquidSdf.Shape,k: Float): Float {
        if(k<=0f && LiquidSdf.surfaceGap(a,b)>0f) return 0f
        var lo=a.x+a.width/2-min(a.width,a.height)/2
        var hi=b.x-b.width/2+min(b.width,b.height)/2
        val y=(a.y+b.y)/2
        repeat(18) {
            val x1=lo+(hi-lo)/3;val x2=hi-(hi-lo)/3
            if(LiquidSdf.distance(a,b,k,x1,y)<LiquidSdf.distance(a,b,k,x2,y)) lo=x1 else hi=x2
        }
        val x=(lo+hi)/2
        if(LiquidSdf.distance(a,b,k,x,y)>=0f) return 0f
        fun edge(sign: Float): Float {
            var low=0f;var high=min(a.height,b.height)
            repeat(15) {
                val mid=(low+high)/2
                if(LiquidSdf.distance(a,b,k,x,y+sign*mid)<0f) low=mid else high=mid
            }
            return (low+high)/2
        }
        return edge(-1f)+edge(1f)
    }
}
