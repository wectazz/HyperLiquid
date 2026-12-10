package com.hyperliquid.module

import android.view.View
import io.github.libxposed.api.XposedModule

/** Commit the native outline's bounds to Xiaomi's existing sibling background in the same frame. */
class BackgroundSyncHooks(
    private val module: XposedModule,
    private val loader: ClassLoader,
    private val configuration: () -> Config,
    private val onTrace: (String) -> Unit,
    private val onError: (Throwable) -> Unit,
) {
    fun install() {
        val updater = loader.loadClass("miui.systemui.dynamicisland.anim.ui.animator.IslandPropertyUpdater")
        val props = loader.loadClass("miui.systemui.dynamicisland.anim.model.IslandAnimProperties")
        val content = loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandContentView")
        val viewField = updater.getDeclaredField("view").apply { isAccessible = true }
        val getBackground = content.superclass.getDeclaredMethod("getBackgroundView")
        val edges = listOf("ContainerClipStart", "ContainerClipTop", "ContainerClipEnd", "ContainerClipBottom")
            .map { props.getDeclaredMethod("get$it") }
        val names = listOf("ActualLeft", "ActualTop", "ActualWidth", "ActualHeight")
        val setters = names.map { getBackground.returnType.getDeclaredMethod("set$it", Int::class.javaPrimitiveType) }
        val getters = names.map { getBackground.returnType.getDeclaredMethod("get$it") }
        var frames = 0
        var staleBounds = 0
        var failures = 0
        var lastTrace = 0L
        module.hook(updater.getDeclaredMethod("updateContainer", props)).intercept { chain ->
            val result = chain.proceed()
            if (configuration().enabled && failures < 3) runCatching {
                val holder = viewField.get(chain.thisObject)
                if (content.isInstance(holder)) {
                    val view = holder as View
                    val background = getBackground.invoke(holder) as? View
                    if (background != null) {
                        val clip = edges.map { (it.invoke(chain.getArg(0)) as Number).toFloat() }
                        val bounds = CollapseGeometry.backgroundBounds(view.translationX, view.translationY,
                            clip[0], clip[1], clip[2], clip[3])
                        if (bounds != null) {
                            if (getters.indices.any { (getters[it].invoke(background) as Int) != bounds[it] }) staleBounds++
                            for (i in bounds.indices) setters[i].invoke(background, bounds[i])
                            background.invalidate()
                            // Hardware rendering can redraw only the child display list, skipping
                            // the window dispatchDraw where the authorized neck is drawn.
                            if (configuration().liquidBridge) (background.parent as? View)?.invalidate()
                            frames++
                            val now = System.nanoTime()
                            if (frames == 1 || now - lastTrace >= 2_000_000_000L) {
                                lastTrace = now
                                onTrace("backgroundSync frames=$frames staleBounds=$staleBounds bounds=${bounds.joinToString()}")
                            }
                        }
                    }
                }
            }.onFailure { failures++; onError(it) }
            result
        }
        val update = updater.getDeclaredMethod("update", props)
        onTrace("backgroundSync installed; updater deopt=" + runCatching { module.deoptimize(update) }.getOrDefault(false))
    }
}
