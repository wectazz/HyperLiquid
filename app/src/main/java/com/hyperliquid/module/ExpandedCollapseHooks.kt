package com.hyperliquid.module

import io.github.libxposed.api.XposedModule
import java.lang.reflect.Array as ReflectArray
import java.lang.reflect.Method

/** One confirmed Xiaomi method; never intercepts global Folme or View animations. */
class ExpandedCollapseHooks(
    private val module: XposedModule,
    private val loader: ClassLoader,
    private val configuration: () -> Config,
    private val onError: (Throwable) -> Unit,
    private val onTrace: (String) -> Unit,
) {
    private fun type(name: String) = loader.loadClass(name)
    private val animator = type("miui.systemui.dynamicisland.anim.ui.animator.IslandSwipeAnimator")
    private val viewType = type("miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView")
    private val factoryType = type("miui.systemui.dynamicisland.anim.ui.animator.IslandAnimStateFactory")
    private val coordsType = type("miui.systemui.dynamicisland.anim.ui.animator.IslandCoordinateCalculator")
    private val stateType = type("miuix.animation.controller.AnimState")
    private val animConfigType = type("miuix.animation.base.AnimConfig")
    private val propertyType = type("miuix.animation.property.FloatProperty")
    private val listenerType = type("miuix.animation.listener.TransitionListener")
    private val delegateType = type("miui.systemui.dynamicisland.anim.DynamicIslandAnimationDelegate")
    private val nativeListener = type("miui.systemui.dynamicisland.anim.DynamicIslandAnimListener")
        .getConstructor(delegateType)
    private val viewField = animator.getDeclaredField("view").apply { isAccessible = true }
    private val factoryField = animator.getDeclaredField("stateFactory").apply { isAccessible = true }
    private val delegateField = animator.getDeclaredField("delegate").apply { isAccessible = true }
    private val folmeField = animator.getDeclaredField("folme").apply { isAccessible = true }
    private val getCoords = factoryType.getMethod("getCoords")
    private val swipe = animator.getDeclaredMethod("swipeUpExpandedAnimation", Float::class.javaPrimitiveType)
    private val add = stateType.getMethod("add", propertyType, Float::class.javaPrimitiveType, LongArray::class.java)
    private val stateConstructor = stateType.getConstructor()
    private val configConstructor = animConfigType.getConstructor()
    private val setEase = animConfigType.getMethod("setEase", Int::class.javaPrimitiveType, FloatArray::class.java)
    private val addListeners = animConfigType.getMethod("addListeners", ReflectArray.newInstance(listenerType, 0).javaClass)
    private val to = type("miuix.animation.FolmeStyle").getMethod("to", Any::class.java, ReflectArray.newInstance(animConfigType, 0).javaClass)
    private val viewMethods = listOf("getExpandedViewHeight", "getExpandedViewWidth", "getExpandedViewY", "getIslandViewMarginTop")
        .associateWith { viewType.getMethod(it) }
    private val coordMethods = listOf("ExpandedStart", "ExpandedEnd", "ExpandedTop", "ExpandedBottom", "BigIslandStart", "BigIslandEnd", "BigIslandTop", "BigIslandBottom")
        .associateWith { coordsType.getMethod("get$it") }
    private val companion = delegateType.getField("Companion").get(null)!!
    private val properties = listOf("CONTAINER_X", "CONTAINER_TRANS_Y", "CONTAINER_CLIP_START_PROGRESS", "CONTAINER_CLIP_END_PROGRESS",
        "CONTAINER_CLIP_TOP_PROGRESS", "CONTAINER_CLIP_BOTTOM_PROGRESS", "EXPANDED_ALPHA", "EXPANDED_SCALE_X", "EXPANDED_SCALE_Y",
        "EXPANDED_TRANS_X", "EXPANDED_TRANS_Y", "EXPANDED_BLUR").associateWith { companion.javaClass.getMethod("get$it").invoke(companion) }
    private val noFlags = LongArray(0)
    private var failures = 0
    private val trace = AnimationTrace()
    private var rejection = ""
    private val contentType = type("miui.systemui.dynamicisland.window.content.DynamicIslandContentView")
    private val dynamicState = type("miui.systemui.dynamicisland.event.DynamicIslandState")
    private val dispatchArguments = arrayOf(contentType, dynamicState, dynamicState, Float::class.javaPrimitiveType!!, Float::class.javaPrimitiveType!!)
    private val dispatch = animator.getDeclaredMethod("onSwipe", *dispatchArguments)

    private fun record(event: AnimationTrace.Event, reason: String) {
        trace.record(event, reason)?.let(onTrace)
    }

    fun install() {
        check(swipe.returnType == Void.TYPE)
        val dispatchHandle = module.hook(dispatch).intercept { chain ->
            record(AnimationTrace.Event.DISPATCH, "native swipe dispatched")
            chain.proceed()
        }
        try { module.hook(swipe).intercept { chain ->
            val config = configuration()
            trace.parameters = "enabled=${config.enabled} collapse=${config.collapse} k=${config.stiffness} damping=${config.damping} mass=${config.mass} sensitivity=${config.elasticity}"
            record(AnimationTrace.Event.UP, "upward hook entered")
            if (!config.enabled || !config.collapse || failures >= 3) {
                record(AnimationTrace.Event.BYPASS, "disabled or circuit breaker: failures=$failures")
                return@intercept chain.proceed()
            }
            val result = runCatching { animate(chain.thisObject!!, chain.getArg(0) as Float, config) }
            if (result.isSuccess && result.getOrThrow()) {
                record(AnimationTrace.Event.TARGET_SENT, "native Folme.to returned successfully")
                null
            } else {
                result.exceptionOrNull()?.let {
                    failures++; onError(it)
                    record(AnimationTrace.Event.ERROR, "${it.javaClass.simpleName}: ${it.message}")
                } ?: record(AnimationTrace.Event.BYPASS, rejection)
                chain.proceed()
            }
        } } catch (t: Throwable) { dispatchHandle.unhook(); throw t }
        // ART can inline the private target into these confirmed callers.
        val callers = listOf(
            animator.getDeclaredMethod("onSwipeExpandedToBig", Float::class.javaPrimitiveType, Float::class.javaPrimitiveType),
            animator.getDeclaredMethod("dispatchSwipe", *dispatchArguments),
            dispatch,
            type("miui.systemui.dynamicisland.anim.ui.animator.IslandGestureAnimator").getDeclaredMethod("onSwipe", *dispatchArguments),
        )
        val results = callers.joinToString { method ->
            "${method.declaringClass.simpleName}.${method.name}=" + runCatching { module.deoptimize(method) }.getOrDefault(false)
        }
        onTrace("Tracing installed; targetsSent=0 (not yet confirmed). Deoptimize: $results")
    }

    private fun value(method: Method, receiver: Any): Float = (method.invoke(receiver) as Number).toFloat()

    private fun animate(receiver: Any, distance: Float, config: Config): Boolean {
        if (!distance.isFinite() || distance > 0) { rejection = "invalid/upward direction rejected"; return false }
        val view = viewField.get(receiver)!!
        val coords = getCoords.invoke(factoryField.get(receiver))!!
        val height = value(viewMethods.getValue("getExpandedViewHeight"), view)
        val width = value(viewMethods.getValue("getExpandedViewWidth"), view)
        val l = value(coordMethods.getValue("ExpandedStart"), coords)
        val r = value(coordMethods.getValue("ExpandedEnd"), coords)
        val t = value(coordMethods.getValue("ExpandedTop"), coords)
        val b = value(coordMethods.getValue("ExpandedBottom"), coords)
        val targetL = value(coordMethods.getValue("BigIslandStart"), coords)
        val targetR = value(coordMethods.getValue("BigIslandEnd"), coords)
        val targetT = value(coordMethods.getValue("BigIslandTop"), coords)
        val targetB = value(coordMethods.getValue("BigIslandBottom"), coords)
        if (!floatArrayOf(height, width, l, r, t, b, targetL, targetR, targetT, targetB).all { it.isFinite() } ||
            width <= 0 || height <= 0 || targetR <= targetL || targetB <= targetT || r <= l || b <= t ||
            targetR - targetL >= r - l || targetB - targetT >= b - t) {
            rejection = "geometry rejected: expanded=${r-l}x${b-t}; target=${targetR-targetL}x${targetB-targetT}; view=${width}x$height"
            return false
        }
        val p = CollapseGeometry.progress(distance * (.5f + config.elasticity.toFloat()), height)
        val left = CollapseGeometry.mix(l, targetL, p)
        val right = CollapseGeometry.mix(r, targetR, p)
        val top = CollapseGeometry.mix(t, targetT, p)
        val bottom = CollapseGeometry.mix(b, targetB, p)
        val state = stateConstructor.newInstance()
        fun set(name: String, number: Float) { add.invoke(state, properties.getValue(name), number, noFlags) }
        set("CONTAINER_X", 0f)
        val y = value(viewMethods.getValue("getExpandedViewY"), view) - value(viewMethods.getValue("getIslandViewMarginTop"), view)
        set("CONTAINER_TRANS_Y", CollapseGeometry.mix(y, 0f, p))
        set("CONTAINER_CLIP_START_PROGRESS", left)
        set("CONTAINER_CLIP_END_PROGRESS", right)
        set("CONTAINER_CLIP_TOP_PROGRESS", top)
        set("CONTAINER_CLIP_BOTTOM_PROGRESS", bottom)
        set("EXPANDED_SCALE_X", (right - left) / width)
        set("EXPANDED_SCALE_Y", (bottom - top) / height)
        set("EXPANDED_TRANS_X", (left + right - l - r) / 2f)
        set("EXPANDED_TRANS_Y", top - t - (height - (bottom - top)) / 2f)
        set("EXPANDED_ALPHA", CollapseGeometry.contentAlpha(p))
        set("EXPANDED_BLUR", if (config.collapseBlur) CollapseGeometry.contentBlur(p) else 0f)
        val listeners = ReflectArray.newInstance(listenerType, 1)
        ReflectArray.set(listeners, 0, nativeListener.newInstance(delegateField.get(receiver)))
        val nativeConfig = configConstructor.newInstance()
        setEase.invoke(nativeConfig, -2, floatArrayOf(config.damping.toFloat(),
            CollapseGeometry.springResponse(config.stiffness, config.mass), config.mass.toFloat()))
        addListeners.invoke(nativeConfig, listeners)
        val configs = ReflectArray.newInstance(animConfigType, 1)
        ReflectArray.set(configs, 0, nativeConfig)
        to.invoke(folmeField.get(receiver), state, configs)
        return true
    }
}
