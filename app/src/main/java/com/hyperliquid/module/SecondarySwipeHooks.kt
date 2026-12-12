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
        val hiddenState=loader.loadClass("${state.name}\$Hidden").getDeclaredConstructor()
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
        val onSwipe=baseContent.getDeclaredMethod("onSwipe",Float::class.javaPrimitiveType,Float::class.javaPrimitiveType,content,state,state)
        module.hook(swipe.getDeclaredMethod("handleSwipe",Float::class.javaPrimitiveType,Float::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType,ArrayList::class.java)).intercept {chain ->
            val target=active.get() ?: return@intercept chain.proceed()
            val owner=chain.thisObject!!
            val expanded=handlers.getValue("Expanded").invoke(owner)
            if(current.invoke(expanded)!=null) return@intercept chain.proceed()
            val big=handlers.getValue("BigIsland").invoke(owner)
            val small=handlers.getValue("SmallIsland").invoke(owner)
            val fx=(chain.getArg(0) as Number).toFloat()
            if(target.small && fx<0 && current.invoke(big)!=null) {
                val v=current.invoke(small) ?: return@intercept chain.proceed()
                val from=getState.invoke(v)
                onSwipe.invoke(v,fx,chain.getArg(1),v,from,change.invoke(from,hiddenState.newInstance()))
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
        trace("secondarySwipe installed: secondary left hides, primary right restores")
    }
}
