package com.hyperliquid.module

import android.graphics.Rect
import android.view.View
import java.lang.ref.WeakReference

/** Snapshot of Xiaomi's visible primary capsule, shared by hooks in the same process. */
object NativeIslandSlots {
    private data class Slot(val bounds:Rect,val pkg:String?,val root:WeakReference<View>,val content:WeakReference<View>)
    @Volatile private var primary:Slot?=null
    @Volatile var impactSerial=0L; private set
    private data class Return(val slot:Slot,val time:Long)
    private val returns=java.util.concurrent.ConcurrentHashMap<String,Return>()
    private val foregroundPrimaries=java.util.concurrent.ConcurrentHashMap<String,Slot>()
    private val landed=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    // A cached foreground owner may outlive Xiaomi's media inactivity timeout.
    fun forgetInactive(view:View) {
        if(primary?.content?.get()===view) primary=null
        foregroundPrimaries.entries.removeIf {it.value.content.get()===view}
        returns.entries.removeIf {it.value.slot.content.get()===view}
    }
    class First(val pkg:String,val started:Long=System.nanoTime()) {
        @Volatile var drawn=false
    }
    @Volatile var first:First?=null
    fun opening(pkg:String) {
        first=null
        foregroundPrimaries.entries.removeIf {it.value.content.get()==null}
        primary?.takeIf {it.pkg!=pkg}?.let {foregroundPrimaries.putIfAbsent(pkg,it)}
    }
    fun update(bounds:Rect?,pkg:String?,root:View?,content:View?) {primary=if(bounds!=null && root!=null && content!=null) Slot(Rect(bounds),pkg,WeakReference(root),WeakReference(content)) else null}
    fun beginReturn(pkg:String) {
        val current=foregroundPrimaries.remove(pkg) ?: primary?.takeIf {it.pkg!=pkg} ?: return
        returns.compute(pkg) {_,old->if(old!=null && System.nanoTime()-old.time<3_000_000_000L) old else Return(current,System.nanoTime())}
    }
    fun returnPrimary(pkg:String):View? {
        val r=returns[pkg] ?: return null
        if(System.nanoTime()-r.time>3_000_000_000L) {returns.remove(pkg,r);return null}
        return r.slot.content.get()
    }
    fun awaitingLanding()=returns.any {(pkg,r)->pkg !in landed && System.nanoTime()-r.time<3_000_000_000L}
    @Volatile var occupiedLandingSerial=0L; private set
    fun landing(pkg:String, occupied:Boolean) {
        landed.add(pkg)
        if(occupied) occupiedLandingSerial++
    }
    fun endReturn(pkg:String) {returns.remove(pkg);landed.remove(pkg)}
    fun impact() {impactSerial++;primary?.root?.get()?.postInvalidateOnAnimation()}
    fun otherPrimary(pkg:String):Rect?=(returns[pkg]?.slot ?: primary?.takeIf {it.pkg!=pkg})?.let {Rect(it.bounds)}
    // Compact activities from one app (timer + stopwatch) are distinct native views.
    fun mergePrimary(content:View):Rect?=primary?.takeIf {
        it.content.get()?.let {main -> main!==content}==true
    }?.let {Rect(it.bounds)}
}
