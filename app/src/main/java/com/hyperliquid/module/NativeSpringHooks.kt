package com.hyperliquid.module

import io.github.libxposed.api.XposedModule

/** Changes Xiaomi's native states; drawing and transition callbacks stay with Xiaomi. */
class NativeSpringHooks(
    private val module: XposedModule,
    private val loader: ClassLoader,
    private val configuration: () -> Config,
    private val inPressGesture: () -> Boolean,
    private val onTrace: (String) -> Unit,
    private val onError: (Throwable) -> Unit,
) {
    private fun type(name: String) = loader.loadClass(name)
    private val configType = type("miuix.animation.base.AnimConfig")
    private val specialType = type("miuix.animation.base.AnimSpecialConfig")
    private val stateType = type("miuix.animation.controller.AnimState")
    private val propertyType = type("miuix.animation.property.FloatProperty")
    private val configConstructor = configType.getConstructor()
    private val specialConstructor = specialType.getConstructor()
    private val copyConfig = configType.getMethod("copy", configType)
    private val setEase = configType.getMethod("setEase", Int::class.javaPrimitiveType, FloatArray::class.java)
    private val easeField = configType.getField("ease")
    private val getSpecial = configType.getMethod("getSpecialConfig", propertyType)
    private val setSpecial = configType.getMethod("setSpecial", propertyType, specialType)
    private val getConfig = stateType.getMethod("getConfig")
    private val getFloat = stateType.getMethod("getFloat", propertyType)
    private val add = stateType.getMethod("add", propertyType, Float::class.javaPrimitiveType, LongArray::class.java)
    private val copyFields = listOf("delay", "flags", "fromSpeed", "startImmediately", "minDuration", "tintMode", "tag")
        .map { configType.getField(it) }
    private val rangeFields = listOf("hasSetSafeValue", "minValue", "maxValue").map { specialType.getField(it) }
    private val delegateType = type("miui.systemui.dynamicisland.anim.DynamicIslandAnimationDelegate")
    private val companion = delegateType.getField("Companion").get(null)!!
    private fun property(name: String) = companion.javaClass.getMethod("get$name").invoke(companion)!!
    private val expandedX = property("EXPANDED_SCALE_X")
    private val expandedY = property("EXPANDED_SCALE_Y")
    private val expandedAlpha = property("EXPANDED_ALPHA")
    private val expandedBlur = property("EXPANDED_BLUR")
    private val smallAlpha = property("SMALL_ISLAND_ALPHA")
    private val clip = listOf("START", "TOP", "END", "BOTTOM").map { property("CONTAINER_CLIP_${it}_PROGRESS") }
    private val currentClip = listOf("Start", "Top", "End", "Bottom")
        .map { delegateType.getDeclaredField("containerClip${it}Progress").apply { isAccessible = true } }
    private val currentAlpha = delegateType.getDeclaredField("expandedAlpha").apply { isAccessible = true }
    private val geometryNames = listOf("CONTAINER_X", "CONTAINER_TRANS_Y", "CONTAINER_CLIP_START_PROGRESS", "CONTAINER_CLIP_END_PROGRESS",
        "CONTAINER_CLIP_TOP_PROGRESS", "CONTAINER_CLIP_BOTTOM_PROGRESS", "EXPANDED_SCALE_X", "EXPANDED_SCALE_Y", "EXPANDED_TRANS_X", "EXPANDED_TRANS_Y",
        "BIG_ISLAND_SCALE", "BIG_ISLAND_X", "BIG_ISLAND_TRANS_X", "BIG_ISLAND_TRANS_Y", "BIG_ISLAND_AREA_LEFT_TRANS_X", "BIG_ISLAND_AREA_RIGHT_TRANS_X",
        "SMALL_ISLAND_SCALE", "SMALL_ISLAND_TRANS_X", "SMALL_ISLAND_TRANS_Y")
    private val geometry = geometryNames.map { companion.javaClass.getMethod("get$it").invoke(companion) }
    private val propertiesType = type("miui.systemui.dynamicisland.anim.model.IslandAnimProperties")
    private val toState = propertiesType.getDeclaredMethod("toAnimState", Boolean::class.javaPrimitiveType)
    private val execute = type("miui.systemui.dynamicisland.anim.ui.animator.IslandTransitionExecutor").getDeclaredMethod(
        "execute", stateType, configType, stateType, Boolean::class.javaPrimitiveType,
        type("kotlin.jvm.functions.Function0"), type("kotlin.jvm.functions.Function1"), type("kotlin.jvm.functions.Function1"),
        type("kotlin.jvm.functions.Function1"), type("kotlin.jvm.functions.Function2"), Boolean::class.javaPrimitiveType,
    )
    private val executorDelegate = execute.declaringClass.getDeclaredField("delegate").apply { isAccessible = true }
    private var states = 0
    private var transitions = 0
    private var failures = 0
    private var lastTrace = Long.MIN_VALUE
    private var lastParameters = ""
    private var collapses = 0
    private var smallReturns = 0

    private fun smallReturnSettings(state: Any, receiver: Any, settings: Config): Config {
        if ((getFloat.invoke(state, smallAlpha) as Float) !in .99f..1f || (getFloat.invoke(state, expandedAlpha) as Float) != 0f) return settings
        val holder = executorDelegate.get(receiver)
        val current = currentClip.map { it.getFloat(holder) }
        val target = clip.map { getFloat.invoke(state, it) as Float }
        val damping = CollapseGeometry.smallReturnDamping(settings.damping,
            current[2] - current[0], current[3] - current[1], target[2] - target[0], target[3] - target[1])
        if (damping <= settings.damping) return settings
        smallReturns++
        onTrace("smallReturn damping=$damping size=${current[2]-current[0]}x${current[3]-current[1]} target=${target[2]-target[0]}x${target[3]-target[1]}")
        return settings.copy(damping = damping)
    }

    private fun decorate(original: Any?, settings: Config, liquid: Boolean = false): Any {
        val result = configConstructor.newInstance()
        if (original != null) copyConfig.invoke(result, original)
        val spring = configConstructor.newInstance()
        setEase.invoke(spring, -2, CollapseGeometry.springFactors(settings))
        val ease = easeField.get(spring)
        // Per-property easing overrides a global ease in Folme. Clone each special config;
        // AnimConfig.copy is shallow and mutating its entries would change Xiaomi's cached configs.
        for ((index, property) in geometry.withIndex()) {
            val special = specialConstructor.newInstance()
            val previous = original?.let { getSpecial.invoke(it, property) }
            if (previous != null) for (field in copyFields + rangeFields) field.set(special, field.get(previous))
            val propertyEase = if (liquid) {
                val name=geometryNames[index]
                val response=settings.liquid.duration * when {
                    name.contains("CLIP_TOP") || name.contains("CLIP_BOTTOM") -> .90f
                    name.contains("CLIP_START") || name.contains("CLIP_END") -> 1.08f
                    name.contains("AREA_") -> 1f + settings.liquid.contentInertia
                    else -> 1f
                }
                val config=configConstructor.newInstance()
                setEase.invoke(config,-2,floatArrayOf(1f-settings.liquid.bounce,response,1f))
                easeField.get(config)
            } else ease
            easeField.set(special, propertyEase)
            setSpecial.invoke(result, property, special)
        }
        return result
    }

    private fun collapseContent(state: Any, nativeConfig: Any, receiver: Any, settings: Config) {
        if (!settings.collapse || currentAlpha.getFloat(executorDelegate.get(receiver)) <= .01f) return
        fun value(property: Any) = getFloat.invoke(state, property) as Float
        val x = value(expandedX); val y = value(expandedY)
        if (value(expandedAlpha) != 0f || x !in .001f..<1f || y !in .001f..<1f) return
        // Keep Xiaomi's scale and translation targets tied to the native contour.
        for ((property, durationScale) in listOf(expandedAlpha to 1.35f, expandedBlur to .7f)) {
            val previous = getSpecial.invoke(nativeConfig, property)
            val special = specialConstructor.newInstance()
            if (previous != null) for (field in copyFields + rangeFields) field.set(special, field.get(previous))
            val easeConfig = configConstructor.newInstance()
            val factors = CollapseGeometry.springFactors(settings)
            factors[0] = 1f; factors[1] *= durationScale
            setEase.invoke(easeConfig, -2, factors)
            easeField.set(special, easeField.get(easeConfig))
            setSpecial.invoke(nativeConfig, property, special)
        }
        add.invoke(state, expandedBlur, if (settings.collapseBlur) 1f else 0f, LongArray(0))
        collapses++
    }

    private fun trace(settings: Config) {
        val parameters = "k=${settings.stiffness} damping=${settings.damping} mass=${settings.mass}"
        val now = System.nanoTime()
        if (parameters != lastParameters || lastTrace == Long.MIN_VALUE || now - lastTrace >= 2_000_000_000L) {
            lastTrace = now; lastParameters = parameters
            onTrace("nativeSpring states=$states transitions=$transitions cardCollapses=$collapses smallReturns=$smallReturns $parameters")
        }
    }

    fun install() {
        val stateHandle = module.hook(toState).intercept { chain ->
            val state = chain.proceed()
            val settings = configuration()
            if (state != null && settings.enabled && !inPressGesture() && failures < 3) runCatching {
                val target = getConfig.invoke(state)
                val decorated = decorate(target, settings)
                copyConfig.invoke(target, decorated)
                states++; trace(settings)
            }.onFailure { failures++; onError(it) }
            state
        }
        try {
            module.hook(execute).intercept { chain ->
                val settings = configuration()
                if (!settings.enabled || failures >= 3 || chain.getArg(3) as Boolean) return@intercept chain.proceed()
                val result = runCatching {
                    val geometrySettings = smallReturnSettings(chain.getArg(0)!!, chain.thisObject!!, settings)
                    decorate(chain.getArg(1), geometrySettings, settings.liquidBridge &&
                        currentAlpha.getFloat(executorDelegate.get(chain.thisObject)) <= .001f &&
                        (getFloat.invoke(chain.getArg(0),expandedAlpha) as Float) == 0f).also {
                        collapseContent(chain.getArg(0)!!, it, chain.thisObject!!, settings)
                    }
                }
                if (result.isFailure) {
                    failures++; onError(result.exceptionOrNull()!!)
                    return@intercept chain.proceed()
                }
                val args = chain.args.toTypedArray()
                args[1] = result.getOrThrow()
                transitions++; trace(settings)
                chain.proceed(args)
            }
        } catch (t: Throwable) { stateHandle.unhook(); throw t }
        // The IslandAnimProperties overload delegates to the AnimState overload.
        val propertyExecute = execute.declaringClass.getDeclaredMethod("execute", propertiesType, configType, propertiesType,
            Boolean::class.javaPrimitiveType, type("kotlin.jvm.functions.Function0"), type("kotlin.jvm.functions.Function1"),
            type("kotlin.jvm.functions.Function1"), type("kotlin.jvm.functions.Function1"), type("kotlin.jvm.functions.Function2"),
            Boolean::class.javaPrimitiveType)
        val deopt = runCatching { module.deoptimize(propertyExecute) }.getOrDefault(false)
        onTrace("nativeSpring installed: state targets and transition configs; delegate deopt=$deopt")
    }
}
