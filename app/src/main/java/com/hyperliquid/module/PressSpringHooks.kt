package com.hyperliquid.module

import android.view.View
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Array as ReflectArray

/** Press uses direct Folme.to calls, outside IslandTransitionExecutor. */
class PressSpringHooks(
    private val module: XposedModule,
    private val loader: ClassLoader,
    private val configuration: () -> Config,
    private val onTrace: (String) -> Unit,
    private val onError: (Throwable) -> Unit,
) {
    private val gesture = ThreadLocal<Boolean>()
    val inGesture: Boolean get() = gesture.get() == true

    fun install() {
        val animator = loader.loadClass("miui.systemui.dynamicisland.anim.ui.animator.IslandGestureAnimator")
        val delegate = loader.loadClass("miui.systemui.dynamicisland.anim.DynamicIslandAnimationDelegate")
        val content = loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandContentView")
        val config = loader.loadClass("miuix.animation.base.AnimConfig")
        val constructor = config.getConstructor()
        val setEase = config.getMethod("setEase", Int::class.javaPrimitiveType, FloatArray::class.java)
        val ease = config.getField("ease")
        val delegateField = animator.getDeclaredField("delegate").apply { isAccessible = true }
        val factoryField = animator.getDeclaredField("stateFactory").apply { isAccessible = true }
        val folmeField = animator.getDeclaredField("folme").apply { isAccessible = true }
        val getCoords = factoryField.type.getDeclaredMethod("getCoords")
        val coordsType = getCoords.returnType
        val coordinates = listOf("BigIslandStart", "BigIslandTop", "BigIslandEnd", "BigIslandBottom",
            "SmallIslandStart", "SmallIslandTop", "SmallIslandEnd", "SmallIslandBottom", "SmallIslandX",
            "ExpandedStart", "ExpandedTop", "ExpandedEnd", "ExpandedBottom")
            .associateWith { coordsType.getDeclaredMethod("get$it") }
        val getY = content.getMethod("getExpandedViewY")
        val getMargin = content.getMethod("getIslandViewMarginTop")
        val companion = delegate.getField("Companion").get(null)!!
        val properties = listOf("CONTAINER_X", "CONTAINER_TRANS_Y", "CONTAINER_CLIP_START_PROGRESS", "CONTAINER_CLIP_TOP_PROGRESS",
            "CONTAINER_CLIP_END_PROGRESS", "CONTAINER_CLIP_BOTTOM_PROGRESS", "BIG_ISLAND_SCALE", "SMALL_ISLAND_SCALE", "EXPANDED_SCALE_X", "EXPANDED_SCALE_Y")
            .associateWith { companion.javaClass.getMethod("get$it").invoke(companion) }
        val state = loader.loadClass("miuix.animation.controller.AnimState")
        val stateConstructor = state.getConstructor()
        val add = state.getMethod("add", loader.loadClass("miuix.animation.property.FloatProperty"), Float::class.javaPrimitiveType, LongArray::class.java)
        val listeners = loader.loadClass("miuix.animation.listener.TransitionListener")
        val addListeners = config.getMethod("addListeners", ReflectArray.newInstance(listeners, 0).javaClass)
        val emptyListener = animator.getDeclaredMethod("emptyAnimListener").apply { isAccessible = true }
        val to = loader.loadClass("miuix.animation.FolmeStyle").getMethod("to", Any::class.java, ReflectArray.newInstance(config, 0).javaClass)
        // A scope prevents these getters changing unrelated transitions on the same delegate.
        val active = ThreadLocal<Pair<Any, Any>>()
        val handles = mutableListOf<io.github.libxposed.api.XposedInterface.HookHandle>()
        var failures = 0
        var presses = 0
        var releases = 0
        var reads = 0
        var targets = 0
        try {
            for (kind in listOf("BigIsland", "SmallIsland", "Expanded")) {
                handles += module.hook(animator.getDeclaredMethod("onPress$kind", content)).intercept { chain ->
                    val scope = active.get()
                    val view = chain.getArg(0) as View
                    // Xiaomi's tablet listener includes additional layout cancellation logic.
                    if (scope == null || scope.first !== delegateField.get(chain.thisObject) ||
                        view.resources.configuration.smallestScreenWidthDp >= 600) return@intercept chain.proceed()
                    val settings = configuration()
                    val sent = runCatching {
                        val coords = getCoords.invoke(factoryField.get(chain.thisObject))!!
                        fun coordinate(name: String) = (coordinates.getValue(name).invoke(coords) as Number).toFloat()
                        val bounds = CollapseGeometry.pressedBounds(coordinate("${kind}Start"), coordinate("${kind}Top"),
                            coordinate("${kind}End"), coordinate("${kind}Bottom"), settings.pressExpansion)
                            ?: return@runCatching false
                        val target = stateConstructor.newInstance()
                        fun value(name: String, value: Float) { add.invoke(target, properties.getValue(name), value, LongArray(0)) }
                        value("CONTAINER_X", if (kind == "SmallIsland") coordinate("SmallIslandX") else 0f)
                        value("CONTAINER_TRANS_Y", if (kind == "Expanded")
                            (getY.invoke(view) as Number).toFloat() - (getMargin.invoke(view) as Number).toFloat() else 0f)
                        for ((index, name) in listOf("START", "TOP", "END", "BOTTOM").withIndex()) {
                            value("CONTAINER_CLIP_${name}_PROGRESS", bounds[index])
                        }
                        val scale = 1f + settings.pressExpansion
                        if (kind == "Expanded") { value("EXPANDED_SCALE_X", scale); value("EXPANDED_SCALE_Y", scale) }
                        else value(if (kind == "BigIsland") "BIG_ISLAND_SCALE" else "SMALL_ISLAND_SCALE", scale)
                        val nativeConfig = constructor.newInstance()
                        ease.set(nativeConfig, scope.second)
                        val listenerArray = ReflectArray.newInstance(listeners, 1)
                        ReflectArray.set(listenerArray, 0, emptyListener.invoke(chain.thisObject))
                        addListeners.invoke(nativeConfig, listenerArray)
                        val configs = ReflectArray.newInstance(config, 1)
                        ReflectArray.set(configs, 0, nativeConfig)
                        to.invoke(folmeField.get(chain.thisObject), target, configs)
                        targets++
                        true
                    }.getOrElse { failures++; onError(it); false }
                    if (sent) null else chain.proceed()
                }
            }
            for (name in listOf("getSCALE_EASE", "getSHOW_EASE")) {
                handles += module.hook(delegate.getDeclaredMethod(name)).intercept { chain ->
                    val scope = active.get()
                    if (scope != null && scope.first === chain.thisObject) {
                        reads++
                        scope.second
                    } else chain.proceed()
                }
            }
            for (name in listOf("scaleEaseClipConfig", "showEaseClipConfig")) {
                handles += module.hook(animator.getDeclaredMethod(name)).intercept { chain ->
                    val result = chain.proceed()
                    active.get()?.let { scope ->
                        if (scope.first === delegateField.get(chain.thisObject)) ease.set(result, scope.second)
                    }
                    result
                }
            }
            for (name in listOf("onPress", "resetPress")) {
                handles += module.hook(animator.getDeclaredMethod(name, content)).intercept { chain ->
                    val outerGesture = gesture.get()
                    gesture.set(true)
                    try {
                        val settings = configuration()
                        if (!settings.enabled || !settings.pressSpring || failures >= 3) return@intercept chain.proceed()
                        val scope = runCatching {
                            val nativeConfig = constructor.newInstance()
                            setEase.invoke(nativeConfig, -2, CollapseGeometry.springFactors(settings))
                            delegateField.get(chain.thisObject)!! to ease.get(nativeConfig)!!
                        }.getOrElse {
                            failures++; onError(it)
                            return@intercept chain.proceed()
                        }
                        val previous = active.get()
                        active.set(scope)
                        try {
                            chain.proceed()
                        } finally {
                            if (previous == null) active.remove() else active.set(previous)
                            if (name == "onPress") presses++ else releases++
                            onTrace("pressSpring presses=$presses releases=$releases targets=$targets easeReads=$reads amount=${settings.pressExpansion} response=${CollapseGeometry.springResponse(settings.stiffness, settings.mass)} damping=${settings.damping}")
                        }
                    } finally {
                        if (outerGesture == null) gesture.remove() else gesture.set(outerGesture)
                    }
                }
            }
            // These private callers can inline the delegate ease getters in the vendor APK.
            val callers = listOf("onPressBigIsland", "onPressSmallIsland", "onPressExpanded", "resetPressBigIsland")
                .map { animator.getDeclaredMethod(it, content) } +
                listOf("resetPressExpanded", "resetPressSmallIsland", "scaleEaseClipConfig", "showEaseClipConfig")
                    .map { animator.getDeclaredMethod(it) } +
                listOf("onPress", "resetPress").flatMap { listOf(delegate.getDeclaredMethod(it, content), animator.getDeclaredMethod(it, content)) } +
                loader.loadClass("miui.systemui.dynamicisland.anim.DynamicIslandAnimationController").let {
                    listOf(it.getDeclaredMethod("onPress", content, Boolean::class.javaPrimitiveType), it.getDeclaredMethod("resetPress", content))
                }
            val deopt = callers.joinToString { "${it.name}=${module.deoptimize(it)}" }
            onTrace("pressSpring installed: native clip + content, no cancel/setTo; $deopt")
        } catch (t: Throwable) {
            handles.forEach { it.unhook() }
            throw t
        }
    }
}
