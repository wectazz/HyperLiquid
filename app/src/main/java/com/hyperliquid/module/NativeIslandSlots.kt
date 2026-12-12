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
    @Volatile var secondaryPackage:String?=null
    private val promoteOnReturn=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val promoting=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    fun opening(pkg:String) {
        if(pkg==secondaryPackage) {promoteOnReturn.add(pkg);foregroundPrimaries.remove(pkg);return}
        promoteOnReturn.remove(pkg)
        foregroundPrimaries.entries.removeIf {it.value.content.get()==null}
        primary?.takeIf {it.pkg!=pkg}?.let {foregroundPrimaries.putIfAbsent(pkg,it)}
    }
    fun update(bounds:Rect?,pkg:String?,root:View?,content:View?) {primary=if(bounds!=null && root!=null && content!=null) Slot(Rect(bounds),pkg,WeakReference(root),WeakReference(content)) else null}
    fun beginReturn(pkg:String) {
        if(promoteOnReturn.remove(pkg)) promoting.add(pkg)
        val current=foregroundPrimaries.remove(pkg) ?: primary?.takeIf {it.pkg!=pkg} ?: return
        returns.compute(pkg) {_,old->if(old!=null && System.nanoTime()-old.time<3_000_000_000L) old else Return(current,System.nanoTime())}
    }
    fun returnPrimary(pkg:String):View? {
        val r=returns[pkg] ?: return null
        if(System.nanoTime()-r.time>3_000_000_000L) {returns.remove(pkg,r);return null}
        return r.slot.content.get()
    }
    fun promotes(pkg:String)=pkg in promoting
    fun selectReturn(pkg:String) {promoting.add(pkg)}
    fun endReturn(pkg:String) {returns.remove(pkg);promoting.remove(pkg)}
    fun impact() {impactSerial++;primary?.root?.get()?.postInvalidateOnAnimation()}
    fun otherPrimary(pkg:String):Rect?=(returns[pkg]?.slot ?: primary?.takeIf {it.pkg!=pkg})?.let {Rect(it.bounds)}
}
