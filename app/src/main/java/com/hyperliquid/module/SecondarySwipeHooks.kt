package com.hyperliquid.module

import android.content.res.Configuration
import android.view.MotionEvent
import android.view.View
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.util.ArrayList
import java.util.WeakHashMap

/** Use Xiaomi's Hidden state, keeping its activity and the primary slot alive. */
class SecondarySwipeHooks(private val module:XposedModule,private val loader:ClassLoader,
    private val config:()->Config,private val trace:(String)->Unit) {
    companion object {
        private val hiddenByUser=WeakHashMap<Any,Boolean>()
        private val merging=WeakHashMap<Any,Boolean>()
        fun isMerging(view:Any?)=merging[view]==true
        private var occlude:((View,android.graphics.Rect,Float,Float)->Unit)?=null
        private val masked=WeakHashMap<Any,Boolean>()
        private var alphaReader:((View)->Float)?=null
        fun bodyAlpha(view:View)=alphaReader?.invoke(view) ?: view.alpha
        fun beforeDraw(view:View,primary:android.graphics.Rect,left:Float,right:Float) {occlude?.invoke(view,primary,left,right)}
        fun keepHidden(view:Any?,kind:String?):Boolean {
            if(view==null) return false
            if(kind!="Hidden") {hiddenByUser.remove(view);merging.remove(view);return false}
            return hiddenByUser[view]==true
        }
    }
    private data class Touch(val small:Boolean,val big:Boolean)
    fun install() {
        val touch=loader.loadClass("miui.systemui.dynamicisland.touch.domain.interactor.DynamicIslandTouchInteractor")
        val smallDown=touch.getDeclaredField("downInSmallIsland").apply {isAccessible=true}
        val bigDown=touch.getDeclaredField("downInBigIsland").apply {isAccessible=true}
        val windowField=touch.getDeclaredField("windowView").apply {isAccessible=true}
        val active=ThreadLocal<Touch>()
        val content=loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandContentView")
        val baseContent=loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView")
        val state=loader.loadClass("miui.systemui.dynamicisland.event.DynamicIslandState")
        val getState=baseContent.getDeclaredMethod("getState")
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
            active.set(Touch(smallDown.getBoolean(chain.thisObject),bigDown.getBoolean(chain.thisObject)))
            try {chain.proceed()} finally {if(previous==null) active.remove() else active.set(previous)}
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
            if(target.big && fx<0) return@intercept null
            if(target.small && fx<0 && current.invoke(big)!=null) {
                // The old native preview faded the circle before it reached the main body.
                // Keep it intact until release; the Hidden transition owns the merge geometry.
                null
            } else if(target.big && fx>0 && current.invoke(small)==null && remembered[owner]?.get()!=null) null
            else chain.proceed()
        }
        module.hook(swipe.getDeclaredMethod("handleAppEvent",loader.loadClass("miui.systemui.dynamicisland.event.DynamicIslandEvent"),
            content,ArrayList::class.java)).intercept {chain ->
            val target=active.get() ?: return@intercept chain.proceed()
            val owner=chain.thisObject!!
            val big=handlers.getValue("BigIsland").invoke(owner)
            val small=handlers.getValue("SmallIsland").invoke(owner)
            val hidden=handlers.getValue("Hidden").invoke(owner)
            val expanded=handlers.getValue("Expanded").invoke(owner)
            val primary=current.invoke(big) ?: return@intercept chain.proceed()
            if(current.invoke(expanded)!=null) return@intercept chain.proceed()
            val name=chain.getArg(0)?.javaClass?.simpleName
            @Suppress("UNCHECKED_CAST") val list=chain.getArg(2) as? ArrayList<Any> ?: return@intercept chain.proceed()
            val secondary=current.invoke(small) as? View
            val saved=remembered[owner]?.get()
            if(SecondarySwipePolicy.idlePrimaryLeft(name,target.big)) {
                NativeIslandSlots.impact()
                trace("secondarySwipe primary left: feedback only; native slots unchanged")
                return@intercept null
            }
            if(SecondarySwipePolicy.hide(name,target.small,secondary!=null)) {
                merging[secondary!!]=true
                setCurrent.invoke(small,null)
                replace.invoke(hidden,secondary,list,true)
                hiddenByUser[secondary!!]=true
                remembered[owner]=WeakReference(secondary!!)
                add.invoke(big,primary,change.invoke(getState.invoke(primary),bigState.newInstance()))
                stop.invoke(handlers.getValue("").invoke(owner))
                trace("secondarySwipe hidden secondary; primary retained; activity not stopped")
                null
            } else if(SecondarySwipePolicy.restore(name,target.big,secondary==null,
                    saved!=null && list.any {it===saved} && getState.invoke(saved)?.javaClass?.simpleName=="Hidden")) {
                list.removeAll {it===saved}
                hiddenByUser.remove(saved)
                fill.invoke(hidden,list)
                replace.invoke(small,saved,list,true)
                add.invoke(big,primary,change.invoke(getState.invoke(primary),bigState.newInstance()))
                stop.invoke(handlers.getValue("").invoke(owner))
                remembered.remove(owner)
                trace("secondarySwipe restored hidden activity to secondary; primary retained")
                null
            } else chain.proceed()
        }
        installHideMotion(baseContent,content,state,getState)
        trace("secondarySwipe installed: secondary left hides, primary right restores")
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
        val pkg=base.getDeclaredMethod("getPkgName")
        val smallWidth=base.getDeclaredMethod("getSmallIslandViewWidth")
        val background=base.getDeclaredMethod("getBackgroundView")
        val hiddenRoots=WeakHashMap<View,Float>()
        val secondaryClips=WeakHashMap<View,android.graphics.Rect?>()
        val alpha=delegate.getDeclaredField("containerAlpha").apply {isAccessible=true}
        val getOwner=base.getDeclaredMethod("getAnimatorDelegate")
        alphaReader={view -> getOwner.invoke(view)?.let {alpha.getFloat(it)} ?: view.alpha}
        occlude={view,primary,left,right ->
            if(config().enabled && config().windowReturn && getState.invoke(view)?.javaClass?.simpleName=="SmallIsland") {
                val location=IntArray(2);view.getLocationOnScreen(location)
                val nativeAlpha=alphaReader!!.invoke(view)
                val fraction=SecondarySwipePolicy.visibleFraction(left,right,primary.right.toFloat())
                if(fraction<1f) {
                    masked[view]=true
                    if(!secondaryClips.containsKey(view)) secondaryClips[view]=view.clipBounds?.let {android.graphics.Rect(it)}
                    val original=secondaryClips[view] ?: android.graphics.Rect(0,0,view.width,view.height)
                    val cut=SecondarySwipePolicy.clipStart(primary.right-location[0].toFloat(),original.left,original.right)
                    view.clipBounds=android.graphics.Rect(cut,original.top,original.right,original.bottom)
                    // Spatial clipping owns emergence; do not also fade the whole native body.
                    view.alpha=nativeAlpha
                } else {
                    masked.remove(view)
                    if(secondaryClips.containsKey(view)) view.clipBounds=secondaryClips.remove(view)
                    view.alpha=nativeAlpha
                }
            } else if(masked.remove(view)==true) {
                if(secondaryClips.containsKey(view)) view.clipBounds=secondaryClips.remove(view)
                view.alpha=alphaReader!!.invoke(view)
            }
        }
        class Merge(val owner:WeakReference<Any>,val left:Float,val right:Float,val clip:android.graphics.Rect?) {
            var done=false
        }
        val merges=WeakHashMap<View,Merge>()
        module.hook(base.getDeclaredMethod("setState",state)).intercept {chain ->
            val contentView=chain.thisObject as View
            if(chain.getArg(0)?.javaClass?.simpleName!="SmallIsland" && secondaryClips.containsKey(contentView))
                contentView.clipBounds=secondaryClips.remove(contentView)
            if(chain.getArg(0)?.javaClass?.simpleName!="SmallIsland") masked.remove(contentView)
            if(chain.getArg(0)?.javaClass?.simpleName!="Hidden") {
                val view=chain.thisObject as View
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
            if(!config().enabled || !config().windowReturn || !keepHidden(view,getState.invoke(view)?.javaClass?.simpleName)) return@intercept target
            val primary=(pkg.invoke(view) as? String)?.let {NativeIslandSlots.otherPrimary(it)} ?: return@intercept target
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
        module.hook(updater.getDeclaredMethod("updateContainer",props)).intercept {chain ->
            val result=chain.proceed()
            val view=holder.get(chain.thisObject) as View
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
