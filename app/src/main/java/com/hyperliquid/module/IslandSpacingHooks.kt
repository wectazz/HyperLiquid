package com.hyperliquid.module

import android.content.Context
import android.util.AttributeSet
import android.view.View
import io.github.libxposed.api.XposedModule
import java.util.WeakHashMap
import kotlin.math.roundToInt

/** One native space field feeds layout, animation targets and touch regions. */
class IslandSpacingHooks(
    private val module: XposedModule,
    private val loader: ClassLoader,
    private val configuration: () -> Config,
    private val onTrace: (String) -> Unit,
    private val onError: (Throwable) -> Unit,
) {
    fun install() {
        val base = loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView")
        val real = loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandContentView")
        val space = base.getDeclaredField("space").apply { isAccessible = true }
        val originals = WeakHashMap<View, Int>()
        var failures = 0
        fun apply(view: View) {
            if (failures >= 3) return
            runCatching {
                val original = originals.getOrPut(view) { space.getInt(view) }
                val extra = if (configuration().enabled && view.resources.configuration.smallestScreenWidthDp < 600)
                    (2f * view.resources.displayMetrics.density).roundToInt() else 0
                val target = original + extra
                if (space.getInt(view) != target) {
                    space.setInt(view, target)
                    onTrace("islandSpacing original=$original extra=$extra target=$target")
                }
            }.onFailure { failures++; onError(it) }
        }
        val constructor = module.hook(base.getDeclaredConstructor(Context::class.java, AttributeSet::class.java)).intercept { chain ->
            val result = chain.proceed()
            apply(chain.thisObject as View)
            result
        }
        try {
            module.hook(real.getDeclaredMethod("calculateBigIslandWidth")).intercept { chain ->
                apply(chain.thisObject as View)
                chain.proceed()
            }
        } catch (t: Throwable) { constructor.unhook(); throw t }
        onTrace("islandSpacing installed: native space +2dp while enabled")
    }
}
