package com.hyperliquid.module

import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import android.view.MotionEvent
import io.github.libxposed.api.XposedModule
import java.util.WeakHashMap
import kotlin.math.min

/** Liquid background replaces the two native fills only for a valid compact transition. */
class IslandBridgeHooks(
    private val module: XposedModule,
    private val loader: ClassLoader,
    private val configuration: () -> Config,
    private val onTrace: (String) -> Unit,
    private val onError: (Throwable) -> Unit,
) {
    private data class Pulse(val root:View,val sx:Float,val sy:Float,val px:Float,val py:Float,val spring:IslandFeedback,var time:Double)
    private data class Arrival(val root:View,val primary:View,val base:Float,val spring:Spring,var time:Double)
    private data class Stroke(val width: Float, val color: Int)
    private data class Candidate(val bounds: BridgeGeometry.Bounds, val identity: Int, val alpha: Float, val fill: Int, val stroke: Stroke, val background: Drawable, val root: View)

    fun install() {
        val windowType = loader.loadClass("miui.systemui.dynamicisland.window.DynamicIslandWindowView")
        val backgroundType = loader.loadClass("miui.systemui.dynamicisland.DynamicIslandBackgroundView")
        val edges = listOf("ActualLeft", "ActualTop", "ActualWidth", "ActualHeight")
            .map { backgroundType.getDeclaredMethod("get$it") }
        val drawable = backgroundType.getDeclaredMethod("getDrawable")
        val getStrokeWidth = backgroundType.getDeclaredMethod("getStokeWidth")
        val baseType = loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView")
        val contentType = loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandContentView")
        val stateType = loader.loadClass("miui.systemui.dynamicisland.event.DynamicIslandState")
        val getState = baseType.getDeclaredMethod("getState")
        val getPackage = baseType.getDeclaredMethod("getPkgName")
        val getBackground = baseType.getDeclaredMethod("getBackgroundView")
        val strokeColorId = loader.loadClass("miui.systemui.dynamicisland.R\$color").getDeclaredField("stroke_color").getInt(null)
        val phases = WeakHashMap<ViewGroup, LiquidPair>()
        val members = WeakHashMap<ViewGroup, BridgeMembers>()
        val compactCommits = WeakHashMap<ViewGroup, Boolean>()
        val surfaces = WeakHashMap<ViewGroup, LiquidSurface>()
        val underlaps=WeakHashMap<ViewGroup,IslandUnderlap>()
        val suppressed = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<View, Boolean>())
        val getContainer = baseType.getDeclaredMethod("getContainer")
        val armedUntil = WeakHashMap<ViewGroup, Double>()
        val touching = WeakHashMap<ViewGroup, Boolean>()
        val pendingCommit = WeakHashMap<ViewGroup, Boolean>()
        val transitionBaselines = WeakHashMap<ViewGroup,Map<Int,String>>()
        val touchBaselines = WeakHashMap<ViewGroup, Map<Int, String>>()
        val cardBlocks = WeakHashMap<ViewGroup, Boolean>()
        val scheduled = WeakHashMap<ViewGroup, Double>()
        val styles = WeakHashMap<View, Stroke>()
        fun windowOf(view: View): ViewGroup? {
            var parent = view.parent
            while (parent is View) {
                if (windowType.isInstance(parent)) return parent as ViewGroup
                parent = parent.parent
            }
            return null
        }
        var failures = 0
        var frames = 0
        var lastTrace = 0L
        var detailedSamples=0
        var detailedAt=0.0
        val getExpanded = baseType.getDeclaredMethod("getExpandedView")
        val pulses=WeakHashMap<ViewGroup,Pulse>()
        var firstEntry:NativeIslandSlots.First?=null
        var entryRoot:View?=null
        var entrySpring:Spring?=null
        var entryTime=0.0
        var observedImpact=NativeIslandSlots.impactSerial
        val arrivals=WeakHashMap<ViewGroup,Arrival>()
        val visibleTopologies=WeakHashMap<ViewGroup,Map<Int,String>>()
        val ordinaryCardCycles=WeakHashMap<ViewGroup,Boolean>()
        data class CompactLayout(val main:Int, val small:Boolean, val landing:Long)
        val layoutStates=WeakHashMap<ViewGroup,CompactLayout>()
        val layoutPending=WeakHashMap<ViewGroup,Runnable>()
        val getAnimator=baseType.getDeclaredMethod("getAnimatorDelegate")
        val isNativeAnimating=getAnimator.returnType.getDeclaredMethod("isAnimating")
        val getNativeRect=baseType.getDeclaredMethod("getBigIslandRect",java.lang.Boolean::class.java)
        val getBigContent=baseType.getDeclaredMethod("getBigIslandView")
        val layoutAnimation=loader.loadClass("miui.systemui.dynamicisland.anim.DynamicIslandAnimationDelegate")
            .getDeclaredMethod("bigIslandChangedAnimation",contentType)

        fun windowBounds(root:View):RectF {
            val e=edges.map {(it.invoke(root) as Number).toFloat()}
            val r=RectF(e[0],e[1],e[2],e[3])
            root.matrix.mapRect(r)
            r.offset(root.left.toFloat(),root.top.toFloat())
            return r
        }
        fun topology(window: ViewGroup,visibleOnly:Boolean=false): Map<Int, String> = (0 until window.childCount).mapNotNull {
            val root = window.getChildAt(it) as? ViewGroup
            val child = if (root != null && backgroundType.isInstance(root) && root.childCount > 0) root.getChildAt(0) else null
            if (root == null || child == null || !baseType.isInstance(child) || (visibleOnly && (root.visibility!=View.VISIBLE || root.alpha<=.02f || SecondarySwipeHooks.bodyAlpha(child)<=.02f))) null else {
                val state = getState.invoke(child)?.javaClass?.simpleName
                if (state in listOf("BigIsland", "SmallIsland")) System.identityHashCode(child) to state!! else null
            }
        }.toMap()
        fun hasExpanded(window: ViewGroup,logicalOnly:Boolean=false): Boolean = (0 until window.childCount).any {
            val root = window.getChildAt(it) as? ViewGroup
            val child = if (root != null && backgroundType.isInstance(root) && root.childCount > 0) root.getChildAt(0) else null
            if (child == null || !baseType.isInstance(child)) false else {
                val expanded = getExpanded.invoke(child) as? View
                getState.invoke(child)?.javaClass?.simpleName in listOf("Expanded", "AppExpanded", "MiniWindowExpanded") ||
                    (!logicalOnly && compactCommits[window]!=true && expanded != null && expanded.visibility == View.VISIBLE && expanded.alpha > .001f)
            }
        }
        fun cancel(window: ViewGroup) {
            arrivals.remove(window)?.let {it.root.translationX=it.base}
            pulses.remove(window)?.let {it.root.scaleX=it.sx;it.root.scaleY=it.sy;it.root.pivotX=it.px;it.root.pivotY=it.py}
            phases.remove(window); members.remove(window); armedUntil.remove(window)
            scheduled.remove(window); pendingCommit.remove(window); transitionBaselines.remove(window);window.invalidate()
        }
        fun schedule(window: ViewGroup, baseline: Map<Int, String>, now:Double=System.nanoTime()/1e9) {
            val settings = configuration()
            if (!settings.enabled || touching[window] == true ||
                cardBlocks[window] == true || hasExpanded(window)) return
            // Several native states in the same dispatch form one transition.
            if (now < (scheduled[window] ?: Double.NEGATIVE_INFINITY)) return
            val current = topology(window)
            if (current == baseline) return
            if(current.size<2 && baseline.size<2) return
            val splittingTopology = current.size >= baseline.size && current.values.count { it == "SmallIsland" } >=
                baseline.values.count { it == "SmallIsland" }
            val merging=(0 until window.childCount).mapNotNull {
                val root=window.getChildAt(it) as? ViewGroup
                if(root!=null && root.childCount>0 && SecondarySwipeHooks.isMerging(root.getChildAt(0))) System.identityHashCode(root.getChildAt(0)) else null
            }.toSet()
            val selected=BridgeMembers.select(baseline,current,merging) ?: return
            val manualMerge=selected.side in merging
            val separating=splittingTopology && !manualMerge
            scheduled[window] = now + .02
            if(settings.enabled && !NativeIslandSlots.awaitingLanding()) NativeIslandSlots.impact()
            if(!settings.liquidBridge) return
            members[window]=selected
            phases.getOrPut(window) { LiquidPair() }.begin(now,separating,manualMerge)
            armedUntil[window] = now + LiquidPair.PAIR_WAIT_SECONDS
            window.invalidate()
            onTrace("liquid scene begin split=$separating response=${LiquidPair.NECK_RESPONSE} members=$selected roles=$baseline->$current")
        }
        SecondarySwipeHooks.onCompactCommit={view ->
            runCatching {
                val window=if(windowType.isInstance(view)) view as ViewGroup else windowOf(view)
                // A new compact swipe interrupts the previous card's settling tail. It is not a card return.
                if(window!=null && !hasExpanded(window,true)) {
                    compactCommits[window]=true
                    val blocked=cardBlocks.remove(window)==true
                    ordinaryCardCycles.remove(window)
                    visibleTopologies[window]=topology(window,true)
                    if(blocked) onTrace("liquid compact commit interrupted previous card settling")
                }
            }.onFailure {onError(it)}
        }
        module.hook(windowType.getDeclaredMethod("dispatchTouchEvent", MotionEvent::class.java)).intercept { chain ->
            val window = chain.thisObject as ViewGroup
            when ((chain.getArg(0) as MotionEvent).actionMasked) {
                MotionEvent.ACTION_DOWN -> { touchBaselines[window] = topology(window); touching[window] = true; cancel(window) }
                MotionEvent.ACTION_UP -> {
                    touching.remove(window)
                    if (pendingCommit.remove(window) == true) schedule(window, touchBaselines[window] ?: emptyMap())
                    touchBaselines.remove(window)
                }
                MotionEvent.ACTION_CANCEL -> { touching.remove(window); touchBaselines.remove(window); cancel(window) }
            }
            chain.proceed()
        }
        module.hook(baseType.getDeclaredMethod("setState", stateType)).intercept { chain ->
            val view = chain.thisObject as View
            val from = getState.invoke(view)?.javaClass?.simpleName
            val to = chain.getArg(0)?.javaClass?.simpleName
            val windowBefore = windowOf(view)
            val baseline = windowBefore?.let { topology(it) } ?: emptyMap()
            val result = chain.proceed()
            if(to=="Hidden" || to=="Deleted" || to=="Empty") NativeIslandSlots.forgetInactive(view)
            windowOf(view)?.let { window ->
                if (from in listOf("Expanded", "AppExpanded", "MiniWindowExpanded") ||
                    to in listOf("Expanded", "AppExpanded", "MiniWindowExpanded")) {
                    compactCommits.remove(window)
                    if(to=="Expanded") ordinaryCardCycles[window]=true
                    cardBlocks[window] = true
                    cancel(window)
                } else if (BridgeGeometry.isCommittedTransition(from, to) && cardBlocks[window] != true) {
                    if (touching[window] == true) pendingCommit[window] = true else transitionBaselines.putIfAbsent(window,baseline)
                }
            }
            result
        }
        val executor=loader.loadClass("miui.systemui.dynamicisland.anim.ui.animator.IslandTransitionExecutor")
        val delegate=executor.getDeclaredField("delegate").apply {isAccessible=true}
        val delegateView=delegate.type.getDeclaredField("view").apply {isAccessible=true}
        val animState=loader.loadClass("miuix.animation.controller.AnimState")
        val animConfig=loader.loadClass("miuix.animation.base.AnimConfig")
        val f0=loader.loadClass("kotlin.jvm.functions.Function0")
        val f1=loader.loadClass("kotlin.jvm.functions.Function1")
        val f2=loader.loadClass("kotlin.jvm.functions.Function2")
        module.hook(executor.getDeclaredMethod("execute",animState,animConfig,animState,Boolean::class.javaPrimitiveType,
            f0,f1,f1,f1,f2,Boolean::class.javaPrimitiveType)).intercept { chain ->
            runCatching {
                val view=delegateView.get(delegate.get(chain.thisObject)) as View
                windowOf(view)?.let { window ->
                    val baseline=transitionBaselines.remove(window)
                    if (baseline != null && chain.getArg(3) != true) schedule(window,baseline)
                }
            }.onFailure {onError(it)}
            chain.proceed()
        }
        val addState = loader.loadClass("miui.systemui.dynamicisland.event.handler.StateHandler")
            .getDeclaredMethod("addState", contentType, stateType)
        onTrace("liquidBridge commit observer deopt=${module.deoptimize(addState)}")
        module.hook(baseType.getDeclaredMethod("updateDarkLightMode", stateType, String::class.java,
            Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)).intercept { chain ->
            val result = chain.proceed()
            runCatching {
                val holder = chain.thisObject as View
                val background = getBackground.invoke(holder) as? View
                if (background != null) {
                    val width = (getStrokeWidth.invoke(background) as Number).toFloat()
                    val keyline = chain.getArg(1) as? String
                    val color = if (keyline.isNullOrEmpty()) holder.resources.getColor(strokeColorId, holder.context.theme)
                        else runCatching { Color.parseColor(keyline).let { (it and 0x00ffffff) or ((Color.alpha(it) * .2).toInt() shl 24) } }.getOrNull()
                    styles[background] = if (chain.getArg(2) as Boolean || color == null) Stroke(0f, Color.TRANSPARENT) else Stroke(width, color)
                }
            }.onFailure { onError(it) }
            result
        }
        module.hook(backgroundType.getDeclaredMethod("onDraw", Canvas::class.java)).intercept { chain ->
            if (chain.thisObject in suppressed) null else chain.proceed()
        }
        val dispatch = windowType.getDeclaredMethod("dispatchDraw", Canvas::class.java)
        check(dispatch.returnType == Void.TYPE)
        module.hook(dispatch).intercept { chain ->
            val settings = configuration()
            val window = chain.thisObject as ViewGroup
            val canvas = chain.getArg(0) as Canvas
            val restore = ArrayList<Pair<Drawable,Int>>(2)
            if (cardBlocks[window] == true && !hasExpanded(window)) {
                val ordinary=ordinaryCardCycles[window]==true
                val moving=ordinary && (0 until window.childCount).any {index ->
                    val root=window.getChildAt(index) as? ViewGroup
                    val child=if(root!=null && backgroundType.isInstance(root) && root.childCount>0) root.getChildAt(0) else null
                    child!=null && baseType.isInstance(child) && getState.invoke(child)?.javaClass?.simpleName in listOf("BigIsland","SmallIsland") &&
                        getAnimator.invoke(child)?.let {isNativeAnimating.invoke(it) as Boolean}==true
                }
                if(ordinary) visibleTopologies[window]=topology(window,true)
                if(!moving) {cardBlocks.remove(window);ordinaryCardCycles.remove(window)} else window.postInvalidateOnAnimation()
            }
            val now = System.nanoTime() / 1e9
            pulses[window]?.let {p ->
                val child=(p.root as? ViewGroup)?.let {if(it.childCount>0) it.getChildAt(0) else null}
                val remainsPrimary=child!=null && baseType.isInstance(child) && getState.invoke(child)?.javaClass?.simpleName=="BigIsland"
                p.spring.step((now-p.time).coerceAtLeast(0.0));p.time=now
                val grow=1f+p.spring.growth.toFloat()
                p.root.scaleX=p.sx*grow;p.root.scaleY=p.sy*grow
                if(!remainsPrimary || p.spring.resting()) {p.root.scaleX=p.sx;p.root.scaleY=p.sy;p.root.pivotX=p.px;p.root.pivotY=p.py;pulses.remove(window)}
                else window.postInvalidateOnAnimation()
            }
            arrivals[window]?.let {a ->
                a.spring.step((now-a.time).coerceAtLeast(0.0));a.time=now
                val edge=(edges[2].invoke(a.primary) as Number).toFloat()
                val left=(edges[0].invoke(a.root) as Number).toFloat()
                val right=(edges[2].invoke(a.root) as Number).toFloat()
                val height=(edges[3].invoke(a.root) as Number).toFloat()-(edges[1].invoke(a.root) as Number).toFloat()
                val offset=min(0f,edge-min(right-left,height)/2-(left+right)/2)
                a.root.translationX=a.base+offset*a.spring.x.toFloat()
                if(a.spring.resting()) {a.root.translationX=a.base;arrivals.remove(window)} else window.postInvalidateOnAnimation()
            }
            var primary:android.graphics.Rect?=null
            var primaryPackage:String?=null
            var primaryRoot:View?=null
            var primaryContent:View?=null
            val windowLocation=IntArray(2);window.getLocationOnScreen(windowLocation)
            for(i in 0 until window.childCount) {
                val root=window.getChildAt(i) as? ViewGroup ?: continue
                if(!backgroundType.isInstance(root) || root.visibility!=View.VISIBLE || root.alpha<=.02f || root.childCount==0) continue
                val child=root.getChildAt(0)
                if(!contentType.isInstance(child) || getState.invoke(child)?.javaClass?.simpleName!="BigIsland") continue
                val r=windowBounds(root)
                r.offset(windowLocation[0].toFloat(),windowLocation[1].toFloat())
                if(r.width()>1 && r.height()>1) {
                    primary=android.graphics.Rect(r.left.toInt(),r.top.toInt(),r.right.toInt(),r.bottom.toInt())
                    primaryPackage=getPackage.invoke(child) as? String
                    primaryRoot=root;primaryContent=child
                    break
                }
            }
            NativeIslandSlots.update(primary,primaryPackage,primaryRoot,primaryContent)
            if(settings.enabled && settings.windowReturn && primaryContent!=null && !hasExpanded(window) && cardBlocks[window]!=true && touching[window]!=true &&
                window.resources.configuration.orientation==Configuration.ORIENTATION_PORTRAIT && window.resources.configuration.smallestScreenWidthDp<600) {
                val main=primaryContent
                val hasSmall=topology(window).values.any {it=="SmallIsland"}
                // AppExpanded can reset Big to solo bounds without changing either compact role.
                val key=CompactLayout(System.identityHashCode(main),hasSmall,if(hasSmall) NativeIslandSlots.occupiedLandingSerial else 0L)
                val previous=layoutStates.put(window,key)
                if(previous!=key && (previous!=null || hasSmall)) {
                    layoutPending.remove(window)?.let {window.removeCallbacks(it)}
                    val refresh=object:Runnable {
                        var attempts=0
                        override fun run() {
                            if(layoutPending[window]!==this) return
                            if((NativeIslandSlots.awaitingLanding() || touching[window]==true) && attempts++<180) {window.postDelayed(this,16);return}
                            layoutPending.remove(window)
                            if(NativeIslandSlots.awaitingLanding() || touching[window]==true) {layoutStates.remove(window);return}
                            if(layoutStates[window]!=key) return
                            layoutStates.remove(window)
                            runCatching {
                                if(!configuration().enabled || !configuration().windowReturn || !window.isAttachedToWindow ||
                                    window.resources.configuration.orientation!=Configuration.ORIENTATION_PORTRAIT || window.resources.configuration.smallestScreenWidthDp>=600 ||
                                    getState.invoke(main)?.javaClass?.simpleName!="BigIsland" || hasExpanded(window)) return
                                if(cardBlocks[window]==true || hasSmall!=topology(window).containsValue("SmallIsland")) return
                                layoutStates[window]=key
                                getAnimator.invoke(main)?.let {
                                    val before=(getBackground.invoke(main) as? View)?.let {root -> edges.map {edge -> edge.invoke(root)}}
                                    val target=getNativeRect.invoke(main,null) as android.graphics.Rect
                                    val width=(getBigContent.invoke(main) as? View)?.width
                                    val expected=listOf(target.left,target.top,target.right,target.bottom)
                                    if(width!=target.width() || before?.map {v -> (v as Number).toInt()}!=expected) {
                                        layoutAnimation.invoke(it,main)
                                        onTrace("layoutSync native primary refreshed small=$hasSmall before=$before target=$target contentWidth=$width")
                                    }
                                    if(hasSmall) window.postDelayed({
                                        runCatching measure@{
                                            if(layoutStates[window]!=key || !main.isAttachedToWindow || touching[window]==true ||
                                                cardBlocks[window]==true || NativeIslandSlots.awaitingLanding() || hasExpanded(window)) return@measure
                                            val roles=topology(window,true)
                                            if(roles[key.main]!="BigIsland") return@measure
                                            val big=windowBounds(getBackground.invoke(main) as View)
                                            for(i in 0 until window.childCount) {
                                                val side=window.getChildAt(i) as? ViewGroup ?: continue
                                                if(roles[System.identityHashCode(side.getChildAt(0))]!="SmallIsland") continue
                                                val small=windowBounds(side)
                                                onTrace("layoutSync landing=${key.landing} gapPx=${small.left-big.right} big=$big small=$small")
                                            }
                                        }.onFailure(onError)
                                    },1000L)
                                }
                            }.onFailure {onError(it)}
                        }
                    }
                    layoutPending[window]=refresh;window.post(refresh)
                }
            }

            val visible=topology(window,true)
            val previousVisible=if(ordinaryCardCycles[window]==true) visibleTopologies[window] else visibleTopologies.put(window,visible)
            val firstLanding=NativeIslandSlots.first
            val opening=firstLanding!=null && firstLanding.pkg==primaryPackage &&
                System.nanoTime()-firstLanding.started<1_800_000_000L
            val appeared=previousVisible?.isEmpty()==true && visible.size==1 && visible.values.single()=="BigIsland" &&
                !opening && touching[window]!=true && cardBlocks[window]!=true && !hasExpanded(window) &&
                !NativeIslandSlots.awaitingLanding()
            if((appeared || NativeIslandSlots.impactSerial!=observedImpact) && primaryRoot!=null && settings.enabled) {
                observedImpact=NativeIslandSlots.impactSerial
                val root=primaryRoot
                val existing=pulses[window]
                if(existing!=null && existing.root===root) existing.spring.repeat() else {
                    existing?.let {it.root.scaleX=it.sx;it.root.scaleY=it.sy;it.root.pivotX=it.px;it.root.pivotY=it.py}
                    val spring=IslandFeedback(settings.pressExpansion.toDouble())
                    val p=Pulse(root,root.scaleX,root.scaleY,root.pivotX,root.pivotY,spring,now)
                    root.pivotX=((edges[0].invoke(root) as Number).toFloat()+(edges[2].invoke(root) as Number).toFloat())/2
                    root.pivotY=((edges[1].invoke(root) as Number).toFloat()+(edges[3].invoke(root) as Number).toFloat())/2
                    pulses[window]=p;window.postInvalidateOnAnimation()
                }
                onTrace("windowReturn primary impact pulse")
            }
            if(visible.size==2 && previousVisible!=null && previousVisible.size<2 &&
                cardBlocks[window]!=true && touching[window]!=true) {
                if(settings.enabled && settings.windowReturn && !arrivals.containsKey(window)) {
                    var smallRoot:ViewGroup?=null
                    var primaryRight:Float?=null
                    var mainRoot:ViewGroup?=null
                    for(i in 0 until window.childCount) {
                        val root=window.getChildAt(i) as? ViewGroup ?: continue
                        if(!backgroundType.isInstance(root) || root.visibility!=View.VISIBLE || root.alpha<=.02f || root.childCount==0) continue
                        val child=root.getChildAt(0)
                        if(!baseType.isInstance(child) || SecondarySwipeHooks.bodyAlpha(child)<=.02f) continue
                        when(getState.invoke(child)?.javaClass?.simpleName) {
                            "BigIsland" -> {primaryRight=(edges[2].invoke(root) as Number).toFloat();mainRoot=root}
                            "SmallIsland" -> smallRoot=root
                        }
                    }
                    val root=smallRoot;val edge=primaryRight
                    if(root!=null && edge!=null && mainRoot!=null) {
                        val left=(edges[0].invoke(root) as Number).toFloat()
                        val right=(edges[2].invoke(root) as Number).toFloat()
                        val top=(edges[1].invoke(root) as Number).toFloat()
                        val bottom=(edges[3].invoke(root) as Number).toFloat()
                        val offset=min(0f,edge-kotlin.math.min(right-left,bottom-top)/2-(left+right)/2)
                        val spring=Spring(1.0).apply {
                            configure(SpringParameters(settings.mass,settings.stiffness,2*settings.damping*kotlin.math.sqrt(settings.stiffness*settings.mass)))
                            retarget(0.0)
                        }
                        val a=Arrival(root,mainRoot,root.translationX,spring,now);arrivals[window]=a
                        root.translationX=a.base+offset;window.postInvalidateOnAnimation()
                        onTrace("sideArrival slide from primary edge offset=$offset")
                    }
                }
                if(!phases.containsKey(window)) {
                    schedule(window,previousVisible,now)
                    onTrace("liquid appearance: second visible compact capsule")
                }
            }
            val underlap=underlaps.getOrPut(window) {IslandUnderlap(onError)}
            val main=primary
            if(settings.enabled && settings.windowReturn && main!=null && primaryRoot!=null &&
                ordinaryCardCycles[window]!=true && !hasExpanded(window) &&
                window.resources.configuration.orientation==Configuration.ORIENTATION_PORTRAIT && window.resources.configuration.smallestScreenWidthDp<600) {
                val body=BridgeGeometry.Bounds(main.left-windowLocation[0].toFloat(),main.top-windowLocation[1].toFloat(),
                    main.right-windowLocation[0].toFloat(),main.bottom-windowLocation[1].toFloat())
                val small=(0 until window.childCount).mapNotNull {index ->
                    val root=window.getChildAt(index) as? ViewGroup ?: return@mapNotNull null
                    if(!backgroundType.isInstance(root) || root.visibility!=View.VISIBLE || root.childCount==0) return@mapNotNull null
                    val child=root.getChildAt(0)
                    if(!baseType.isInstance(child) || getState.invoke(child)?.javaClass?.simpleName!="SmallIsland") return@mapNotNull null
                    val e=edges.map {(it.invoke(root) as Number).toFloat()}
                    val r=RectF(e[0],e[1],e[2],e[3]);root.matrix.mapRect(r);r.offset(root.left.toFloat(),root.top.toFloat())
                    root to BridgeGeometry.Bounds(r.left,r.top,r.right,r.bottom)
                }
                underlap.update(primaryRoot,body,small)
            } else underlap.update(null,null,emptyList())
            if (!settings.enabled || !settings.liquidBridge || failures >= 3 || touching[window] == true ||
                cardBlocks[window] == true || !phases.containsKey(window)) phases.remove(window)
            else runCatching {
                val resources = window.resources.configuration
                if (resources.orientation != Configuration.ORIENTATION_PORTRAIT || resources.smallestScreenWidthDp >= 600) {
                    phases.remove(window)
                } else {
                    val candidates = (0 until window.childCount).mapNotNull { index ->
                        val root = window.getChildAt(index) as? ViewGroup ?: return@mapNotNull null
                        if (!backgroundType.isInstance(root) || root.visibility != View.VISIBLE || root.alpha <= .02f || root.childCount == 0) return@mapNotNull null
                        val child = root.getChildAt(0)
                        if (!baseType.isInstance(child)) return@mapNotNull null
                        // Fade-out and incoming native roots may coexist; only compact logical states qualify.
                        if (getState.invoke(child)?.javaClass?.simpleName !in listOf("BigIsland", "SmallIsland", "Hidden", "Deleted", "Empty")) return@mapNotNull null
                        val body = (getContainer.invoke(child) as? View)?.background as? GradientDrawable ?: return@mapNotNull null
                        val native = drawable.invoke(root) as? GradientDrawable ?: return@mapNotNull null
                        val e = edges.map { (it.invoke(root) as Number).toFloat() }
                        val rect = RectF(e[0], e[1], e[2], e[3])
                        root.matrix.mapRect(rect); rect.offset(root.left.toFloat(),root.top.toFloat())
                        val bounds = BridgeGeometry.Bounds(rect.left,rect.top,rect.right,rect.bottom)
                        if (!bounds.valid() || bounds.height > window.width*.15f || bounds.width < bounds.height*.6f) return@mapNotNull null
                        val style = styles[root] ?: Stroke(0f,Color.TRANSPARENT)
                        val alpha = min(root.alpha,SecondarySwipeHooks.bodyAlpha(child))*body.alpha/255f
                        val fill = body.color?.defaultColor ?: return@mapNotNull null
                        Candidate(bounds,System.identityHashCode(child),alpha,fill,style,body,root)
                    }.sortedBy { it.bounds.cx }
                    val selected=members[window]
                    val pair=candidates.filter {selected!=null && it.identity in selected}
                    if (pair.size == 2) {
                        val a=pair[0];val b=pair[1]
                        fun shape(c: Candidate) = LiquidSdf.Shape(c.bounds.cx,c.bounds.cy,c.bounds.width,c.bounds.height)
                        val phase=phases[window]
                        if (phase != null) {
                            val frame=phase.sample(now,shape(a),shape(b),settings.liquid,
                                LiquidPair.TRANSITION_RESPONSE,LiquidPair.NECK_RESPONSE)
                            if(detailedSamples<100 && now-detailedAt>=.06) {
                                detailedSamples++;detailedAt=now
                                onTrace("liquid detail time=$now phase=${frame.phase} neck=${frame.thickness} k=${frame.smoothing} active=${frame.active} a=${a.bounds} b=${b.bounds} ${phase.motionTrace()}")
                            }
                            if (frame.active) {
                                val location=IntArray(2);window.getLocationOnScreen(location)
                                val camera=window.rootWindowInsets?.displayCutout?.boundingRects?.firstOrNull {
                                    it.top < location[1]+window.height && it.bottom > location[1]
                                }?.let { cutout ->
                                    val cx=cutout.exactCenterX()-location[0]
                                    val native=pair.firstOrNull { cx in it.bounds.left..it.bounds.right }?.bounds
                                    if (native == null) null else {
                                        // DisplayCutout includes reserved margins, not just physical glass.
                                        // Preserve only the region already covered by Xiaomi, never add a camera bubble.
                                        val r=RectF(cutout).apply {offset(-location[0].toFloat(),-location[1].toFloat())}
                                        if (!r.intersect(native.left,native.top,native.right,native.bottom)) null
                                        else LiquidSdf.Shape(r.centerX(),r.centerY(),r.width(),r.height())
                                    }
                                }
                                fun color(c: Candidate) = (c.fill and 0x00ffffff) or
                                    ((Color.alpha(c.fill)*c.alpha).toInt().coerceIn(0,255) shl 24)
                                val surface=surfaces.getOrPut(window) { LiquidSurface() }
                                val commonFill=if(phase.isManualMerge) color(if(a.bounds.width>=b.bounds.width) a else b) else null
                                surface.draw(canvas,frame,commonFill ?: color(a),commonFill ?: color(b),a.stroke.color,min(a.stroke.width,b.stroke.width),camera)
                                // Scope is restored in finally even if Xiaomi's children throw.
                                // No second black body or internal stock outline underneath the union.
                                for (c in pair) {
                                    restore += c.background to c.background.alpha
                                    c.background.alpha=0; suppressed.add(c.root)
                                }
                                frames++
                                if (System.nanoTime()-lastTrace>2_000_000_000L) {
                                    lastTrace=System.nanoTime()
                                    onTrace("liquid frames=$frames backend=${surface.backend} phase=${frame.phase} neck=${frame.thickness} k=${frame.smoothing}")
                                }
                            }
                            if (frame.active) window.postInvalidateOnAnimation()
                            else {
                                phases.remove(window);members.remove(window);armedUntil.remove(window)
                                onTrace("liquid complete residual=${frame.residual}px phase=${frame.phase}")
                            }
                        }
                    } else if (now < (armedUntil[window] ?: 0.0)) window.postInvalidateOnAnimation()
                    else { phases.remove(window);members.remove(window);armedUntil.remove(window) }
                }
            }.onFailure { failures++;phases.remove(window);onError(it) }
            // Only the single native compact island is present. Transform its whole draw
            // pass together, without writing scale/pivot into Xiaomi's animated views.
            val first=NativeIslandSlots.first
            var saved:Int?=null
            if(first!=null && settings.enabled && settings.windowReturn && primary!=null &&
                primaryPackage==first.pkg && visible.size==1 && visible.values.single()=="BigIsland" &&
                touching[window]!=true && !hasExpanded(window) && restore.isEmpty() &&
                System.nanoTime()-first.started<1_800_000_000L) {
                if(firstEntry!==first && !first.drawn) {
                    firstEntry=first
                    entryRoot=primaryRoot
                    entryTime=now
                    entrySpring=IslandFeedback.entry((primary.height().toDouble()/primary.width()).coerceIn(.18,1.0),
                        settings.pressExpansion.toDouble(),settings.firstArrivalSpeed.toDouble())
                    first.drawn=true
                    onTrace("windowReturn first compact draw bounds=$primary")
                }
                if(firstEntry===first && entryRoot===primaryRoot) entrySpring?.let {spring ->
                    spring.step((now-entryTime).coerceAtLeast(0.0))
                    entryTime=now
                    if(kotlin.math.abs(spring.x-1)<.001 && kotlin.math.abs(spring.velocity)<.03) {
                        NativeIslandSlots.first=null
                        entrySpring=null
                        entryRoot=null
                    } else {
                        saved=canvas.save()
                        canvas.scale(spring.x.toFloat(),(.78+.22*spring.x).toFloat(),
                            primary.exactCenterX()-windowLocation[0],primary.exactCenterY()-windowLocation[1])
                        window.postInvalidateOnAnimation()
                    }
                }
            } else if(firstEntry!=null) {
                entryRoot=null
                entrySpring=null
                firstEntry=null
            }
            try { chain.proceed() } finally {
                saved?.let {canvas.restoreToCount(it)}
                suppressed.clear()
                for ((background,alpha) in restore) background.alpha=alpha
            }
        }
        onTrace("liquid installed: scoped compact SDF background, native content and controllers")
    }
}
