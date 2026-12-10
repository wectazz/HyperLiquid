package com.hyperliquid.module

import android.view.View
import android.view.ViewGroup
import io.github.libxposed.api.XposedModule
import java.util.WeakHashMap

/** Preserve Xiaomi's spring-driven surface, cancel its scale only for inner content. */
class ForegroundHooks(
    private val module: XposedModule,
    private val loader: ClassLoader,
    private val configuration: () -> Config,
    private val onTrace: (String) -> Unit,
    private val onError: (Throwable) -> Unit,
) {
    private data class Original(val sx: Float, val sy: Float, val x: Float, val y: Float)
    private val originals = WeakHashMap<View, Original>()

    private fun compensate(parent: ViewGroup) {
        val sx = parent.scaleX; val sy = parent.scaleY
        if (!sx.isFinite() || !sy.isFinite() || sx < .1f || sy < .1f) return
        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            val original = originals.getOrPut(child) { Original(child.scaleX, child.scaleY, child.translationX, child.translationY) }
            child.scaleX = original.sx / sx; child.scaleY = original.sy / sy
            child.translationX = ContentTransform.translation(sx, parent.pivotX, child.left + child.pivotX, original.x)
            child.translationY = ContentTransform.translation(sy, parent.pivotY, child.top + child.pivotY, original.y)
        }
    }

    fun install() {
        val updater = loader.loadClass("miui.systemui.dynamicisland.anim.ui.animator.IslandPropertyUpdater")
        val props = loader.loadClass("miui.systemui.dynamicisland.anim.model.IslandAnimProperties")
        val content = loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandContentView")
        val base = content.superclass
        val viewField = updater.getDeclaredField("view").apply { isAccessible = true }
        val getters = mapOf("updateBigIsland" to base.getDeclaredMethod("getBigIslandView"),
            "updateSmallIsland" to base.getDeclaredMethod("getSmallIslandView"),
            "updateExpanded" to base.getDeclaredMethod("getExpandedView"))
        val areas = listOf("getBigIslandAreaLeft", "getBigIslandAreaRight").map { base.getDeclaredMethod(it) }
        var failures = 0
        var reported = false
        for ((name, getter) in getters) module.hook(updater.getDeclaredMethod(name, props)).intercept { chain ->
            val result = chain.proceed()
            val holder = viewField.get(chain.thisObject)
            if (content.isInstance(holder) && failures < 3) runCatching {
                if (configuration().enabled) {
                    if (name == "updateBigIsland") for (area in areas) (area.invoke(holder) as? View)?.apply {
                        translationX = 0f; translationY = 0f
                    }
                    (getter.invoke(holder) as? ViewGroup)?.let(::compensate)
                    if (!reported) { reported = true; onTrace("rigidContent applied: native surface spring retained, inner scale compensated") }
                } else {
                    for ((view, original) in originals) {
                        view.scaleX = original.sx; view.scaleY = original.sy
                        view.translationX = original.x; view.translationY = original.y
                    }
                    originals.clear()
                }
            }.onFailure { failures++; onError(it) }
            result
        }
        onTrace("rigidContent installed: inner compensation, native surface unchanged")
    }
}
