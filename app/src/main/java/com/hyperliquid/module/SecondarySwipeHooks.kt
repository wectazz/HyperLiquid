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
        fun keepHidden(view:Any?,kind:String?):Boolean {
            if(view==null) return false
            if(kind!="Hidden") {hiddenByUser.remove(view);return false}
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
            val list=chain.getArg(3) as? List<*>
            val hasHidden=list?.any {it!=null && getState.invoke(it)?.javaClass?.simpleName=="Hidden"}==true
            if(target.big && fx<0 && !hasHidden) return@intercept null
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
            if(SecondarySwipePolicy.idlePrimaryLeft(name,target.big,list.any {getState.invoke(it)?.javaClass?.simpleName=="Hidden"})) {
                NativeIslandSlots.impact()
                trace("secondarySwipe primary left without hidden activity: feedback only")
                return@intercept null
            }
            if(SecondarySwipePolicy.hide(name,target.small,secondary!=null)) {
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
        module.hook(base.getDeclaredMethod("setState",state)).intercept {chain ->
            if(chain.getArg(0)?.javaClass?.simpleName!="Hidden") {
                val view=chain.thisObject as View
                (background.invoke(view) as? View)?.let {root -> hiddenRoots.remove(root)?.let {root.alpha=it}}
            }
            chain.proceed()
        }
        val mergeStates=WeakHashMap<Any,Boolean>()
        val fullSmall=delegate.getDeclaredMethod("getSmallIslandAnimState").apply {isAccessible=true}
        val getFloat=animState.getDeclaredMethod("getFloat",property)
        val circleGeometry=listOf("CONTAINER_CLIP_START_PROGRESS","CONTAINER_CLIP_END_PROGRESS","CONTAINER_CLIP_TOP_PROGRESS",
            "CONTAINER_CLIP_BOTTOM_PROGRESS","SMALL_ISLAND_SCALE")
            .map {companion.javaClass.getMethod("get$it").invoke(companion)}
        module.hook(delegate.getDeclaredMethod("getHiddenAnimState")).intercept {chain ->
            val target=chain.proceed() ?: return@intercept null
            val view=viewField.get(chain.thisObject) as View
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
            mergeStates[chain.thisObject!!]=true
            trace("secondarySwipe native merge target center=$center width=$width")
            target
        }
        val executor=loader.loadClass("miui.systemui.dynamicisland.anim.ui.animator.IslandTransitionExecutor")
        val ownerField=executor.getDeclaredField("delegate").apply {isAccessible=true}
        val f0=loader.loadClass("kotlin.jvm.functions.Function0")
        val f1=loader.loadClass("kotlin.jvm.functions.Function1")
        val f2=loader.loadClass("kotlin.jvm.functions.Function2")
        val invoke=f1.getDeclaredMethod("invoke",Any::class.java)
        val alpha=delegate.getDeclaredField("containerAlpha").apply {isAccessible=true}
        module.hook(executor.getDeclaredMethod("execute",animState,loader.loadClass("miuix.animation.base.AnimConfig"),animState,
            Boolean::class.javaPrimitiveType,f0,f1,f1,f1,f2,Boolean::class.javaPrimitiveType)).intercept {chain ->
            val owner=ownerField.get(chain.thisObject)
            if(mergeStates.remove(owner)!=true) return@intercept chain.proceed()
            val args=chain.args.toTypedArray()
            for(index in listOf(6,7)) {
                val original=args[index]
                args[index]=java.lang.reflect.Proxy.newProxyInstance(loader,arrayOf(f1)) {_,method,values ->
                    if(method.name=="invoke") {
                        val view=viewField.get(owner) as View
                        if(getState.invoke(view)?.javaClass?.simpleName=="Hidden") {
                            alpha.setFloat(owner,0f)
                            view.alpha=0f
                            (background.invoke(view) as? View)?.let {root -> hiddenRoots.putIfAbsent(root,root.alpha);root.alpha=0f}
                        }
                        original?.let {invoke.invoke(it,values?.get(0))}
                    } else null
                }
            }
            chain.proceed(args)
        }
        module.deoptimize(delegate.getDeclaredMethod("smallIslandToHiddenAnimation",content,Boolean::class.javaPrimitiveType,Boolean::class.javaPrimitiveType))
    }
}
