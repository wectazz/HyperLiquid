package com.hyperliquid.module

import android.content.res.Configuration
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.util.ArrayList
import java.util.WeakHashMap

/** Use Xiaomi's Hidden state while keeping activities alive. */
class SecondarySwipeHooks(private val module:XposedModule,private val loader:ClassLoader,
    private val config:()->Config,private val trace:(String)->Unit) {
    companion object {
        private val hiddenByUser=WeakHashMap<Any,Boolean>()
        private val merging=WeakHashMap<Any,Boolean>()
        var onCompactCommit:((View)->Unit)?=null
        fun isMerging(view:Any?)=merging[view]==true
        private var alphaReader:((View)->Float)?=null
        fun bodyAlpha(view:View)=alphaReader?.invoke(view) ?: view.alpha
        fun keepHidden(view:Any?,kind:String?):Boolean {
            if(view==null) return false
            if(kind!="Hidden") {hiddenByUser.remove(view);merging.remove(view);return false}
            return hiddenByUser[view]==true
        }
    }
    private val lastHides=WeakHashMap<View,SecondarySwipePolicy.CutoutFade>()
    private var prepareLastHide:((View)->Unit)?=null
    private data class Touch(val small:Boolean,val big:Boolean,val window:View,val cancelled:Boolean,val default:Boolean) {
        val primary get()=SecondarySwipePolicy.primaryTarget(big,small,default)
    }
    fun install() {
        val touch=loader.loadClass("miui.systemui.dynamicisland.touch.domain.interactor.DynamicIslandTouchInteractor")
        val smallDown=touch.getDeclaredField("downInSmallIsland").apply {isAccessible=true}
        val bigDown=touch.getDeclaredField("downInBigIsland").apply {isAccessible=true}
        val defaultDown=touch.getDeclaredField("downInDefault").apply {isAccessible=true}
        val windowField=touch.getDeclaredField("windowView").apply {isAccessible=true}
        val active=ThreadLocal<Touch>()
        val content=loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandContentView")
        val baseContent=loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView")
        val state=loader.loadClass("miui.systemui.dynamicisland.event.DynamicIslandState")
        val getState=baseContent.getDeclaredMethod("getState")
        val getBackground=baseContent.getDeclaredMethod("getBackgroundView")
        val background=loader.loadClass("miui.systemui.dynamicisland.DynamicIslandBackgroundView")
        val leftEdge=background.getDeclaredMethod("getActualLeft")
        val rightEdge=background.getDeclaredMethod("getActualWidth")
        val stretches=WeakHashMap<View,IslandStretch>()
        val change=state.getDeclaredMethod("changeToState",state)
        val bigState=loader.loadClass("${state.name}\$BigIsland").getDeclaredConstructor()
        val base=loader.loadClass("miui.systemui.dynamicisland.event.handler.StateHandler")
        val current=base.getDeclaredMethod("getCurrent")
        val setCurrent=base.getDeclaredMethod("setCurrent",content)
        val add=base.getDeclaredMethod("addState",content,state)
        val stop=base.getDeclaredMethod("stop")
        val replace=base.getDeclaredMethod("handleReplacedState",content,ArrayList::class.java,java.lang.Boolean::class.java)
        val fill=base.getDeclaredMethod("handleFillInState",ArrayList::class.java)
        val event=loader.loadClass("miui.systemui.dynamicisland.event.EventCoordinator")
        val handlers=listOf("BigIsland","SmallIsland","Hidden","Expanded","").associateWith {
            event.getDeclaredMethod("get${it}StateHandler")
        }
        val swipe=loader.loadClass("miui.systemui.dynamicisland.event.SwipeEventCoordinator")
        val remembered=WeakHashMap<Any,WeakReference<View>>()
        module.hook(touch.getDeclaredMethod("onTouchEvent",MotionEvent::class.java,String::class.java)).intercept {chain ->
            val view=windowField.get(chain.thisObject) as View
            val c=view.resources.configuration
            if(!config().enabled || !config().windowReturn || c.orientation!=Configuration.ORIENTATION_PORTRAIT || c.smallestScreenWidthDp>=600)
                return@intercept chain.proceed()
            val previous=active.get()
            val motion=chain.getArg(0) as MotionEvent
            active.set(Touch(smallDown.getBoolean(chain.thisObject),bigDown.getBoolean(chain.thisObject),view,motion.actionMasked==MotionEvent.ACTION_CANCEL,defaultDown.getBoolean(chain.thisObject)))
            try {chain.proceed()} finally {
                if(motion.actionMasked==MotionEvent.ACTION_UP || motion.actionMasked==MotionEvent.ACTION_CANCEL) stretches[view]?.release()
                if(previous==null) active.remove() else active.set(previous)
            }
        }
        module.hook(swipe.getDeclaredMethod("handleSwipe",Float::class.javaPrimitiveType,Float::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType,ArrayList::class.java)).intercept {chain ->
            val target=active.get() ?: return@intercept chain.proceed()
            val owner=chain.thisObject!!
            val expanded=handlers.getValue("Expanded").invoke(owner)
            if(current.invoke(expanded)!=null) return@intercept chain.proceed()
            val big=handlers.getValue("BigIsland").invoke(owner)
            val small=handlers.getValue("SmallIsland").invoke(owner)
            val fx=(chain.getArg(0) as Number).toFloat()
            val fy=(chain.getArg(1) as Number).toFloat()
            if(abs(fx)<=abs(fy)) {stretches[target.window]?.release();return@intercept chain.proceed()}
            // Compact horizontal previews must not rotate Xiaomi's entire slot queue.
            val hiddenList=chain.getArg(3) as? ArrayList<*>
            val available=hiddenList?.any {it!=null && getState.invoke(it)?.javaClass?.simpleName=="Hidden"}==true
            val preview=SecondarySwipePolicy.action(if(fx<0) "SwipeLeft" else "SwipeRight",target.primary,target.small,
                current.invoke(big)!=null,current.invoke(small)!=null,available)
            val outward=preview==SecondarySwipePolicy.Action.STRETCH
            if(target.default && current.invoke(big)==null) return@intercept null
            val holder=(if(target.primary) current.invoke(big) else if(target.small) current.invoke(small) else null) as? View
            if(holder==null) return@intercept chain.proceed()
            if(outward) {
                val root=getBackground.invoke(holder) as? View
                if(root!=null) {
                    var stretch=stretches[target.window]
                    if(stretch==null || stretch.root!==root || stretch.finished) {
                        stretch?.close()
                        val left=(leftEdge.invoke(root) as Number).toFloat()
                        val right=(rightEdge.invoke(root) as Number).toFloat()
                        if(right>left) {
                            val expected=getState.invoke(holder)?.javaClass?.simpleName
                            val neighbor=if(target.primary) (current.invoke(small) as? View)?.let {getBackground.invoke(it) as? View} else null
                            val clearance=if(neighbor==null) (right-left)*.12f else
                                ((leftEdge.invoke(neighbor) as Number).toFloat()-right-4f*root.resources.displayMetrics.density).coerceAtLeast(0f)
                            stretch=IslandStretch(root,right-left,left,right,clearance,
                                {config().enabled && config().windowReturn && getState.invoke(holder)?.javaClass?.simpleName==expected},trace,
                                {closed -> if(stretches[target.window]===closed) stretches.remove(target.window)})
                            stretches[target.window]=stretch
                        } else stretch=null
                    }
                    stretch?.pull(fx.toDouble())
                }
            } else stretches[target.window]?.release()
            null
        }
        module.hook(swipe.getDeclaredMethod("resetSwipe",Float::class.javaPrimitiveType,Float::class.javaPrimitiveType,ArrayList::class.java)).intercept {chain ->
            val target=active.get()
            val fx=(chain.getArg(0) as Number).toFloat();val fy=(chain.getArg(1) as Number).toFloat()
            if(target!=null && (target.primary || target.small) && abs(fx)>abs(fy) &&
                current.invoke(handlers.getValue("Expanded").invoke(chain.thisObject))==null) null else chain.proceed()
        }
        module.hook(swipe.getDeclaredMethod("handleAppEvent",loader.loadClass("miui.systemui.dynamicisland.event.DynamicIslandEvent"),
            content,ArrayList::class.java)).intercept {chain ->
            val target=active.get() ?: return@intercept chain.proceed()
            val owner=chain.thisObject!!
            val big=handlers.getValue("BigIsland").invoke(owner)
            val small=handlers.getValue("SmallIsland").invoke(owner)
            val hidden=handlers.getValue("Hidden").invoke(owner)
            val expanded=handlers.getValue("Expanded").invoke(owner)
            val primary=current.invoke(big)
            if(current.invoke(expanded)!=null) return@intercept chain.proceed()
            val name=chain.getArg(0)?.javaClass?.simpleName
            @Suppress("UNCHECKED_CAST") val list=chain.getArg(2) as? ArrayList<Any> ?: return@intercept chain.proceed()
            val secondary=current.invoke(small) as? View
            fun validHidden(v:Any?)=v!=null && list.any {it===v} && getState.invoke(v)?.javaClass?.simpleName=="Hidden"
            val saved=remembered[owner]?.get()?.takeIf {validHidden(it)} ?: list.firstOrNull {validHidden(it)}
            if(target.cancelled && name in listOf("SwipeLeft","SwipeRight")) return@intercept null
            if(primary==null) {
                if(target.default && name in listOf("SwipeLeft","SwipeRight") && saved!=null) {
                    list.removeAll {it===saved};hiddenByUser.remove(saved);remembered.remove(owner)
                    fill.invoke(hidden,list)
                    setCurrent.invoke(big,saved)
                    add.invoke(big,saved,change.invoke(getState.invoke(saved),bigState.newInstance()))
                    stop.invoke(handlers.getValue("").invoke(owner))
                    trace("secondarySwipe restored last hidden activity from default camera area")
                    return@intercept null
                }
                return@intercept chain.proceed()
            }
            fun keepPrimary() {
                if(getState.invoke(primary)?.javaClass?.simpleName!="BigIsland")
                    add.invoke(big,primary,change.invoke(getState.invoke(primary),bigState.newInstance()))
            }
            val decision=SecondarySwipePolicy.action(name,target.primary,target.small,true,secondary!=null,saved!=null)
            if(name in listOf("SwipeLeft","SwipeRight")) trace("secondarySwipe decision=$decision event=$name big=${target.big} small=${target.small} default=${target.default} primaryState=${getState.invoke(primary)?.javaClass?.simpleName} secondaryState=${secondary?.let {getState.invoke(it)?.javaClass?.simpleName}} hidden=${saved!=null}")
            when(decision) {
                SecondarySwipePolicy.Action.HIDE_PRIMARY -> {
                    onCompactCommit?.invoke(target.window)
                    stretches.remove(target.window)?.close()
                    primary as View
                    runCatching { prepareLastHide?.invoke(primary) }.onFailure { trace("cutout fallback: ${it.javaClass.simpleName}") }
                    hiddenByUser[primary]=true
                    setCurrent.invoke(big,null)
                    replace.invoke(hidden,primary,list,true)
                    remembered[owner]=WeakReference(primary)
                    stop.invoke(handlers.getValue("").invoke(owner))
                    trace("secondarySwipe primary $name: all activities hidden and still running")
                    null
                }
                SecondarySwipePolicy.Action.HIDE_SECONDARY -> {
                    onCompactCommit?.invoke(target.window)
                    merging[secondary!!]=true
                    hiddenByUser[secondary]=true
                    setCurrent.invoke(small,null)
                    replace.invoke(hidden,secondary,list,true)
                    remembered[owner]=WeakReference(secondary)
                    keepPrimary()
                    stop.invoke(handlers.getValue("").invoke(owner))
                    trace("secondarySwipe secondary left: hidden with primary retained")
                    null
                }
                SecondarySwipePolicy.Action.RESTORE -> {
                    onCompactCommit?.invoke(target.window)
                    stretches.remove(target.window)?.close()
                    list.removeAll {it===saved}
                    hiddenByUser.remove(saved)
                    if(secondary!=null) {
                        setCurrent.invoke(small,null)
                        merging[secondary]=true
                        hiddenByUser[secondary]=true
                        replace.invoke(hidden,secondary,list,true)
                        remembered[owner]=WeakReference(secondary)
                    } else remembered.remove(owner)
                    fill.invoke(hidden,list)
                    replace.invoke(small,saved,list,true)
                    keepPrimary()
                    stop.invoke(handlers.getValue("").invoke(owner))
                    trace("secondarySwipe outward: restored hidden activity to secondary")
                    null
                }
                SecondarySwipePolicy.Action.STRETCH -> {stretches[target.window]?.release();null}
                SecondarySwipePolicy.Action.NATIVE -> chain.proceed()
            }
        }
        installHideMotion(baseContent,content,state,getState)
        trace("secondarySwipe installed: single activity hides either way; right restores Hidden; native content alpha")
    }

    private fun installHideMotion(base:Class<*>,content:Class<*>,state:Class<*>,getState:java.lang.reflect.Method) {
        val delegate=loader.loadClass("miui.systemui.dynamicisland.anim.DynamicIslandAnimationDelegate")
        val viewField=delegate.getDeclaredField("view").apply {isAccessible=true}
        val companion=delegate.getField("Companion").get(null)!!
        val property=loader.loadClass("miuix.animation.property.FloatProperty")
        val animState=loader.loadClass("miuix.animation.controller.AnimState")
        val add=animState.getDeclaredMethod("add",property,Float::class.javaPrimitiveType,LongArray::class.java)
        val properties=listOf("CONTAINER_X","CONTAINER_ALPHA","SMALL_ISLAND_ALPHA","SMALL_ISLAND_BLUR")
            .associateWith {companion.javaClass.getMethod("get$it").invoke(companion)}
        val smallWidth=base.getDeclaredMethod("getSmallIslandViewWidth")
        val background=base.getDeclaredMethod("getBackgroundView")
        val hiddenRoots=WeakHashMap<View,Float>()
        val alpha=delegate.getDeclaredField("containerAlpha").apply {isAccessible=true}
        val getOwner=base.getDeclaredMethod("getAnimatorDelegate")
        alphaReader={view -> getOwner.invoke(view)?.let {alpha.getFloat(it)} ?: view.alpha}
        class Merge(val owner:WeakReference<Any>,val left:Float,val right:Float,val clip:android.graphics.Rect?) {
            var done=false
        }
        val merges=WeakHashMap<View,Merge>()
        module.hook(base.getDeclaredMethod("setState",state)).intercept {chain ->
            if(chain.getArg(0)?.javaClass?.simpleName!="Hidden") {
                val view=chain.thisObject as View
                lastHides.remove(view)
                merges.remove(view)?.let {view.clipBounds=it.clip}
                merging.remove(view)
                (background.invoke(view) as? View)?.let {root -> hiddenRoots.remove(root)?.let {root.alpha=it}}
            }
            chain.proceed()
        }
        val fullSmall=delegate.getDeclaredMethod("getSmallIslandAnimState").apply {isAccessible=true}
        val getFloat=animState.getDeclaredMethod("getFloat",property)
        val circleGeometry=listOf("CONTAINER_CLIP_START_PROGRESS","CONTAINER_CLIP_END_PROGRESS","CONTAINER_CLIP_TOP_PROGRESS",
            "CONTAINER_CLIP_BOTTOM_PROGRESS","SMALL_ISLAND_SCALE")
            .map {companion.javaClass.getMethod("get$it").invoke(companion)}
        module.hook(delegate.getDeclaredMethod("getHiddenAnimState")).intercept {chain ->
            val target=chain.proceed() ?: return@intercept null
            val view=viewField.get(chain.thisObject) as View
            if(merges[view]?.done==true) return@intercept target
            if(!config().enabled || !config().windowReturn || !isMerging(view) || !keepHidden(view,getState.invoke(view)?.javaClass?.simpleName)) return@intercept target
            val primary=NativeIslandSlots.mergePrimary(view) ?: return@intercept target
            val width=(smallWidth.invoke(view) as Number).toFloat()
            val circle=fullSmall.invoke(chain.thisObject)
            (background.invoke(view) as? View)?.z=0f
            for(p in circleGeometry) add.invoke(target,p,getFloat.invoke(circle,p),LongArray(0))
            val center=SecondarySwipePolicy.mergeCenter(primary.left.toFloat(),primary.right.toFloat(),width)
            val x=center-view.resources.displayMetrics.widthPixels/2f
            for((name,value) in listOf("CONTAINER_X" to x,"CONTAINER_ALPHA" to 1f,"SMALL_ISLAND_ALPHA" to 1f,"SMALL_ISLAND_BLUR" to 0f))
                add.invoke(target,properties.getValue(name),value,LongArray(0))
            val originalClip=if(merges.containsKey(view)) merges.getValue(view).clip else view.clipBounds?.let {android.graphics.Rect(it)}
            merges[view]=Merge(WeakReference(chain.thisObject!!),primary.left.toFloat(),primary.right.toFloat(),originalClip)
            merging[view]=true
            trace("secondarySwipe native merge target center=$center width=$width")
            target
        }
        val updater=loader.loadClass("miui.systemui.dynamicisland.anim.ui.animator.IslandPropertyUpdater")
        val props=loader.loadClass("miui.systemui.dynamicisland.anim.model.IslandAnimProperties")
        val holder=updater.getDeclaredField("view").apply {isAccessible=true}
        val startClip=props.getDeclaredMethod("getContainerClipStart")
        val endClip=props.getDeclaredMethod("getContainerClipEnd")
        val topClip=props.getDeclaredMethod("getContainerClipTop")
        val bottomClip=props.getDeclaredMethod("getContainerClipBottom")
        // Read Xiaomi's own portrait target once per manual last-slot hide.
        runCatching {
            val coords=delegate.getDeclaredMethod("getCoords").apply {isAccessible=true}
            val edges=listOf("Start","Top","End","Bottom").map {coords.returnType.getDeclaredMethod("getCutout$it")}
            prepareLastHide={view ->
                val calculator=coords.invoke(getOwner.invoke(view))
                val (l,t,r,b)=edges.map {(it.invoke(calculator) as Number).toFloat()}
                if(r>l && b>t) lastHides[view]=SecondarySwipePolicy.CutoutFade(l,t,r,b,6f*view.resources.displayMetrics.density)
            }
        }.onFailure {trace("cutout target unavailable: ${it.javaClass.simpleName}")}
        module.hook(updater.getDeclaredMethod("updateContainer",props)).intercept {chain ->
            val result=chain.proceed()
            val view=holder.get(chain.thisObject) as View
            lastHides[view]?.let {fade ->
                val settings=config()
                if(!settings.enabled || !settings.windowReturn || getState.invoke(view)?.javaClass?.simpleName!="Hidden") {
                    lastHides.remove(view)
                } else {
                    val frame=chain.getArg(0)
                    fun edge(method:java.lang.reflect.Method)=(method.invoke(frame) as Number).toFloat()
                    val x=view.translationX
                    val y=view.translationY
                    view.alpha=fade.sample(x+edge(startClip),y+edge(topClip),x+edge(endClip),y+edge(bottomClip))
                }
            }
            val merge=merges[view] ?: return@intercept result
            if(getState.invoke(view)?.javaClass?.simpleName!="Hidden") return@intercept result
            val location=IntArray(2);view.getLocationOnScreen(location)
            val current=chain.getArg(0)
            val left=location[0]+(startClip.invoke(current) as Number).toFloat()
            val right=location[0]+(endClip.invoke(current) as Number).toFloat()
            if(!merge.done && SecondarySwipePolicy.absorbed(left,right,merge.left,merge.right)) {
                merge.done=true;merging.remove(view)
                trace("secondarySwipe absorbed: bounds=$left..$right primary=${merge.left}..${merge.right}")
            }
            if(merge.done) {
                merge.owner.get()?.let {alpha.setFloat(it,0f)}
                view.alpha=0f
                (background.invoke(view) as? View)?.let {root -> hiddenRoots.putIfAbsent(root,root.alpha);root.alpha=0f}
            } else {
                val original=merge.clip ?: android.graphics.Rect(0,0,view.width,view.height)
                val cut=SecondarySwipePolicy.clipStart(merge.right-location[0],original.left,original.right)
                view.clipBounds=android.graphics.Rect(cut,original.top,original.right,original.bottom)
                view.alpha=(merge.owner.get()?.let {alpha.getFloat(it)} ?: view.alpha)*SecondarySwipePolicy.visibleFraction(left,right,merge.right)
            }
            result
        }
        module.deoptimize(delegate.getDeclaredMethod("smallIslandToHiddenAnimation",content,Boolean::class.javaPrimitiveType,Boolean::class.javaPrimitiveType))
    }
}
