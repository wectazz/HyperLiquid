package com.hyperliquid.module

import android.view.View
import io.github.libxposed.api.XposedModule
import java.util.WeakHashMap
import kotlin.math.abs

/** Only an upward drag owns this binding; normal tap-to-expand transitions remain native. */
class CollapseContentSyncHooks(
    private val module: XposedModule,
    private val loader: ClassLoader,
    private val configuration: () -> Config,
    private val onTrace: (String) -> Unit,
    private val onError: (Throwable) -> Unit,
) {
    private val tracked = WeakHashMap<View, Long>()
    fun track(holder: Any) { tracked[holder as View] = System.nanoTime() }
    fun clear() { tracked.clear() }

    private fun fit(holder: View, surface: View, clip: List<Float>): Boolean {
        if (surface.visibility != View.VISIBLE || surface.alpha <= .001f) return false
        var x = surface.left.toFloat(); var y = surface.top.toFloat()
        var parent = surface.parent
        while (parent !== holder && parent is View) {
            if (parent.scaleX != 1f || parent.scaleY != 1f || parent.rotation != 0f) return false
            x += parent.left + parent.translationX - parent.scrollX
            y += parent.top + parent.translationY - parent.scrollY
            parent = parent.parent
        }
        if (parent !== holder) return false
        val fit = CollapseGeometry.fitContent(surface.width.toFloat(), surface.height.toFloat(), x, y,
            surface.pivotX, surface.pivotY, clip[0], clip[1], clip[2], clip[3]) ?: return false
        surface.scaleX = fit[0]; surface.scaleY = fit[1]
        surface.translationX = fit[2]; surface.translationY = fit[3]
        return true
    }

    fun install() {
        val updater = loader.loadClass("miui.systemui.dynamicisland.anim.ui.animator.IslandPropertyUpdater")
        val props = loader.loadClass("miui.systemui.dynamicisland.anim.model.IslandAnimProperties")
        val base = loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView")
        val viewField = updater.getDeclaredField("view").apply { isAccessible = true }
        val getExpanded = base.getDeclaredMethod("getExpandedView")
        val getBig = base.getDeclaredMethod("getBigIslandView")
        val getSmall = base.getDeclaredMethod("getSmallIslandView")
        val areas = listOf("getBigIslandAreaLeft", "getBigIslandAreaRight").map { base.getDeclaredMethod(it) }
        val getDelegate = base.getDeclaredMethod("getAnimatorDelegate")
        val isAnimating = getDelegate.returnType.getDeclaredMethod("isAnimating")
        val edges = listOf("ContainerClipStart", "ContainerClipTop", "ContainerClipEnd", "ContainerClipBottom")
            .map { props.getDeclaredMethod("get$it") }
        var frames = 0
        var compactFrames = 0
        var failures = 0
        var lastTrace = 0L
        module.hook(updater.getDeclaredMethod("updateExpanded", props)).intercept { chain ->
            val result = chain.proceed()
            val holder = viewField.get(chain.thisObject) as View
            val since = tracked[holder]
            if (since != null) runCatching {
                val config = configuration()
                val expanded = getExpanded.invoke(holder) as? View
                if (!config.enabled || !config.collapse || failures >= 3) {
                    tracked.remove(holder)
                } else {
                    val clip = edges.map { (it.invoke(chain.getArg(0)) as Number).toFloat() }
                    if (expanded != null && fit(holder, expanded, clip)) frames++
                    val big = getBig.invoke(holder) as? View
                    if (big != null && big.visibility == View.VISIBLE && big.alpha > .001f) {
                        for (area in areas) (area.invoke(holder) as? View)?.apply { translationX = 0f; translationY = 0f }
                        if (fit(holder, big, clip)) compactFrames++
                    }
                    val small = getSmall.invoke(holder) as? View
                    if (small != null && fit(holder, small, clip)) compactFrames++
                    val now = System.nanoTime()
                    if (frames + compactFrames == 1 || now - lastTrace >= 2_000_000_000L) {
                        lastTrace = now; onTrace("collapseContentSync expanded=$frames compact=$compactFrames tracked=${tracked.size}")
                    }
                    val full = expanded != null && abs(clip[2] - clip[0] - expanded.width) < .5f && abs(clip[3] - clip[1] - expanded.height) < .5f
                    val collapsed = expanded == null || expanded.visibility != View.VISIBLE || expanded.alpha <= .001f
                    val idle = !(isAnimating.invoke(getDelegate.invoke(holder)) as Boolean)
                    if (idle && ((full && now - since > 150_000_000L) || (collapsed && now - since > 1_000_000_000L))) tracked.remove(holder)
                }
            }.onFailure { failures++; tracked.remove(holder); onError(it) }
            result
        }
        onTrace("collapseContentSync installed: upward swipe and its completion only")
    }
}
