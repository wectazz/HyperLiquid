package com.hyperliquid.module

import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.math.ln
import kotlin.math.max

/** Geometry only; original Xiaomi state callbacks continue to own commit/cancel. */
object CollapseGeometry {
    /** Budget the resting spring's overshoot against the destination, not the expanded card. */
    fun smallReturnDamping(damping: Double, width: Float, height: Float, targetWidth: Float, targetHeight: Float): Double {
        if (!damping.isFinite() || !floatArrayOf(width, height, targetWidth, targetHeight).all { it.isFinite() && it > 0 }) return damping
        var result = damping
        for ((start, target) in listOf(width to targetWidth, height to targetHeight)) {
            if (start <= target) continue
            val overshoot = (target * .08 / (start - target)).coerceAtMost(1.0)
            val decay = -ln(overshoot)
            result = max(result, decay / sqrt(PI * PI + decay * decay))
        }
        return result
    }
    fun pressedBounds(left: Float, top: Float, right: Float, bottom: Float, amount: Float): FloatArray? {
        if (!floatArrayOf(left, top, right, bottom, amount).all { it.isFinite() } ||
            right <= left || bottom <= top || amount !in 0f..<1f) return null
        val dx = (right - left) * amount / 2f
        val dy = (bottom - top) * amount / 2f
        return floatArrayOf(left - dx, top - dy, right + dx, bottom + dy)
    }
    /** Match a content View's transformed corners to the current native contour. */
    fun fitContent(width: Float, height: Float, layoutX: Float, layoutY: Float, pivotX: Float, pivotY: Float,
        left: Float, top: Float, right: Float, bottom: Float): FloatArray? {
        if (!floatArrayOf(width, height, layoutX, layoutY, pivotX, pivotY, left, top, right, bottom).all { it.isFinite() } ||
            width <= 0 || height <= 0 || right <= left || bottom <= top) return null
        val sx = (right - left) / width
        val sy = (bottom - top) / height
        return floatArrayOf(sx, sy, left - layoutX - pivotX * (1f - sx), top - layoutY - pivotY * (1f - sy))
    }
    /** Xiaomi's background ActualWidth/Height fields are right/bottom coordinates. */
    fun backgroundBounds(tx: Float, ty: Float, left: Float, top: Float, right: Float, bottom: Float): IntArray? {
        val values = floatArrayOf(left + tx, top + ty, right + tx, bottom + ty)
        if (!values.all { it.isFinite() } || right <= left || bottom <= top) return null
        val bounds = values.map { it.toInt() }.toIntArray()
        return bounds.takeIf { it[2] > it[0] && it[3] > it[1] }
    }
    /** Mass is already included in response. FolmeCore does not divide decay by mass. */
    fun springFactors(config: Config): FloatArray = floatArrayOf(
        config.damping.toFloat(), springResponse(config.stiffness, config.mass), 1f,
    )

    /** Compact transitions use the same main spring; liquid controls only refine geometry. */
    fun compactSpringFactors(config: Config, propertyName: String): FloatArray = springFactors(config).apply {
        this[1] *= when {
            propertyName.contains("CLIP_TOP") || propertyName.contains("CLIP_BOTTOM") -> .90f
            propertyName.contains("CLIP_START") || propertyName.contains("CLIP_END") -> 1.08f
            propertyName.contains("AREA_") -> 1f + config.liquid.contentInertia
            else -> 1f
        }
    }

    fun springResponse(stiffness: Double, mass: Double): Float {
        require(stiffness.isFinite() && stiffness > 0 && mass.isFinite() && mass > 0)
        return (2 * PI * sqrt(mass / stiffness)).toFloat()
    }
    fun progress(upwardDistance: Float, expandedHeight: Float): Float {
        require(upwardDistance.isFinite() && expandedHeight.isFinite() && expandedHeight > 0)
        val t = (abs(upwardDistance) / (expandedHeight * .8f)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    // A held swipe previews the size change only. Xiaomi owns the final move on release.
    fun heldBounds(left:Float,top:Float,right:Float,bottom:Float,
                   compactWidth:Float,compactHeight:Float,progress:Float):FloatArray {
        val fraction=.30f*progress.coerceIn(0f,1f)
        val dx=(right-left-compactWidth)*fraction/2f
        val dy=(bottom-top-compactHeight)*fraction/2f
        return floatArrayOf(left+dx,top+dy,right-dx,bottom-dy)
    }

    fun mix(start: Float, end: Float, progress: Float): Float = start + (end - start) * progress
    fun contentAlpha(progress: Float): Float = (1f - progress.coerceIn(0f, 1f).let { it * it })
    fun contentBlur(progress: Float): Float = progress.coerceIn(0f, 1f) * .6f
}
