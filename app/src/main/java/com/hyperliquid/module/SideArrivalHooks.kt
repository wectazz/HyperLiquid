package com.hyperliquid.module

import android.content.res.Configuration
import android.view.View
import io.github.libxposed.api.XposedModule
import java.util.ArrayList

/** Keep the occupied primary slot; arrivals use Xiaomi's existing small-slot handler. */
class SideArrivalHooks(private val module:XposedModule,private val loader:ClassLoader,
    private val config:()->Config,private val trace:(String)->Unit) {
    fun install() {
        val big=loader.loadClass("miui.systemui.dynamicisland.event.handler.BigIslandStateHandler")
        val small=loader.loadClass("miui.systemui.dynamicisland.event.handler.SmallIslandStateHandler")
        val base=loader.loadClass("miui.systemui.dynamicisland.event.handler.StateHandler")
        val content=loader.loadClass("miui.systemui.dynamicisland.window.content.DynamicIslandContentView")
        val getCurrent=big.getDeclaredMethod("getCurrent")
        val getNext=base.getDeclaredMethod("getNext")
        val state=content.getMethod("getState")
        val smallState=loader.loadClass("miui.systemui.dynamicisland.event.DynamicIslandState\$SmallIsland").getDeclaredConstructor()
        val pkg=content.getMethod("getPkgName")
        val setCurrent=big.getDeclaredMethod("setCurrent",content)
        val smallCurrent=small.getDeclaredMethod("getCurrent")
        val setSmallCurrent=small.getDeclaredMethod("setCurrent",content)
        val stateType=loader.loadClass("miui.systemui.dynamicisland.event.DynamicIslandState")
        val addState=base.getDeclaredMethod("addState",content,stateType)
        val changeState=stateType.getDeclaredMethod("changeToState",stateType)
        val bigState=loader.loadClass("miui.systemui.dynamicisland.event.DynamicIslandState\$BigIsland").getDeclaredConstructor()
        val hiddenState=loader.loadClass("miui.systemui.dynamicisland.event.DynamicIslandState\$Hidden").getDeclaredConstructor()
        fun userHidden(incoming:Any?)=config().enabled && config().windowReturn &&
            SecondarySwipeHooks.keepHidden(incoming,incoming?.let {state.invoke(it)?.javaClass?.simpleName})
        fun primary(handler:Any,incoming:Any?):Any? {
            if(!config().enabled || !config().windowReturn || incoming !is View) return null
            val c=incoming.resources.configuration
            if(c.orientation!=Configuration.ORIENTATION_PORTRAIT || c.smallestScreenWidthDp>=600) return null
            val name=pkg.invoke(incoming) as? String
            val chosen=name?.let {NativeIslandSlots.returnPrimary(it)} ?: getCurrent.invoke(handler)
            if(chosen===incoming || chosen==null || state.invoke(chosen)?.javaClass?.simpleName in listOf("Deleted","Empty","Init")) return null
            return chosen
        }
        fun returning(incoming:Any?)=incoming?.let {pkg.invoke(it) as? String}?.let {NativeIslandSlots.returnPrimary(it)!=null}==true
        fun promote(incoming:Any?):Boolean {
            if(incoming !is View || !config().enabled || !config().windowReturn) return false
            val c=incoming.resources.configuration
            if(c.orientation!=Configuration.ORIENTATION_PORTRAIT || c.smallestScreenWidthDp>=600) return false
            return SideArrivalPolicy.promoteToPrimary(state.invoke(incoming)?.javaClass?.simpleName,
                (pkg.invoke(incoming) as? String)?.let {NativeIslandSlots.promotes(it)}==true)
        }
        module.hook(big.getDeclaredMethod("calculateCollapse",content)).intercept {chain ->
            val incoming=chain.getArg(0)
            if(userHidden(incoming)) return@intercept hiddenState.newInstance()
            if(promote(incoming)) return@intercept bigState.newInstance()
            val p=primary(chain.thisObject!!,incoming)
            if(p!=null && SideArrivalPolicy.routeToSmall(state.invoke(p)?.javaClass?.simpleName,
                incoming?.let {state.invoke(it)?.javaClass?.simpleName},returning(incoming),false)) smallState.newInstance() else chain.proceed()
        }
        val replace=small.getDeclaredMethod("handleReplacedState",content,ArrayList::class.java,java.lang.Boolean::class.java)
        val replaceBig=big.getDeclaredMethod("handleReplacedState",content,ArrayList::class.java,java.lang.Boolean::class.java)
        val stop=base.getDeclaredMethod("stop")
        module.hook(replaceBig).intercept {chain ->
            val incoming=chain.getArg(0)
            val name=incoming?.let {pkg.invoke(it) as? String}
            if(name!=null && NativeIslandSlots.wantsPromotion(name) && !NativeIslandSlots.promotes(name)) {
                val owner=java.lang.ref.WeakReference(chain.thisObject!!)
                val selected=java.lang.ref.WeakReference(incoming)
                val hidden=chain.getArg(1)
                NativeIslandSlots.whenLanded(name) {
                    val handler=owner.get();val view=selected.get()
                    if(handler!=null && view!=null && state.invoke(view)?.javaClass?.simpleName !in listOf("Deleted","Empty")) {
                        replaceBig.invoke(handler,view,hidden,false)
                        stop.invoke(handler)
                    }
                }
            }
            if(userHidden(incoming)) {
                addState.invoke(chain.thisObject,incoming,changeState.invoke(state.invoke(incoming),hiddenState.newInstance()))
                return@intercept null
            }
            if(promote(incoming)) {
                val next=getNext.invoke(chain.thisObject)
                if(next!=null && small.isInstance(next)) {
                    val old=getCurrent.invoke(chain.thisObject)
                    if(smallCurrent.invoke(next)===incoming) setSmallCurrent.invoke(next,null)
                    setCurrent.invoke(chain.thisObject,incoming)
                    addState.invoke(chain.thisObject,incoming,changeState.invoke(state.invoke(incoming),bigState.newInstance()))
                    if(old!=null && old!==incoming) {
                        if(smallCurrent.invoke(next)===old)
                            addState.invoke(next,old,changeState.invoke(state.invoke(old),smallState.newInstance()))
                        else replace.invoke(next,old,chain.getArg(1),true)
                    }
                    trace("sideArrival selected activity promoted to native main slot")
                    return@intercept null
                }
            }
            val kind=if(incoming!=null) state.invoke(incoming)?.javaClass?.simpleName else null
            val p=primary(chain.thisObject!!,incoming)
            val isReturn=returning(incoming)
            if(p!=null && SideArrivalPolicy.routeToSmall(state.invoke(p)?.javaClass?.simpleName,kind,isReturn,chain.getArg(2)==true)) {
                val next=getNext.invoke(chain.thisObject)
                if(next!=null && small.isInstance(next)) {
                    if(isReturn) {
                        setCurrent.invoke(chain.thisObject,p)
                        if(state.invoke(p)?.javaClass?.simpleName!="BigIsland")
                            addState.invoke(chain.thisObject,p,changeState.invoke(state.invoke(p),bigState.newInstance()))
                        if(smallCurrent.invoke(next)===p) setSmallCurrent.invoke(next,null)
                    }
                    if(smallCurrent.invoke(next)===incoming)
                        addState.invoke(next,incoming,changeState.invoke(state.invoke(incoming),smallState.newInstance()))
                    else replace.invoke(next,incoming,chain.getArg(1),true)
                    trace("sideArrival kept primary; incoming=$kind returning=$isReturn routed to native small slot")
                    return@intercept null
                }
            }
            chain.proceed()
        }
        val wc=loader.loadClass("miui.systemui.dynamicisland.window.DynamicIslandWindowViewController")
        val resolve=wc.getDeclaredMethod("resolveCollapseState",content,Boolean::class.javaPrimitiveType)
        module.hook(resolve).intercept {chain ->
            if(chain.getArg(1)!=true && userHidden(chain.getArg(0))) hiddenState.newInstance()
            else if(chain.getArg(1)!=true && promote(chain.getArg(0))) bigState.newInstance()
            else if(chain.getArg(1)!=true && returning(chain.getArg(0)) && config().enabled && config().windowReturn)
                smallState.newInstance() else chain.proceed()
        }
        val coordinator=loader.loadClass("miui.systemui.dynamicisland.event.DynamicIslandEventCoordinator")
        module.deoptimize(coordinator.getDeclaredMethod("calculateCollapse",content,java.lang.Boolean::class.java))
        val expanded=loader.loadClass("miui.systemui.dynamicisland.event.handler.ExpandedStateHandler")
        module.deoptimize(expanded.getDeclaredMethod("handleReplacedState",content,ArrayList::class.java,java.lang.Boolean::class.java))
        trace("sideArrival installed: occupied main retained, native right slot for arrivals")
    }
}
