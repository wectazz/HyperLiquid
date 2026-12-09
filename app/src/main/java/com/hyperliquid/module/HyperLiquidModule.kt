package com.hyperliquid.module

import android.content.Context
import android.graphics.Canvas
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import java.util.WeakHashMap
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

class HyperLiquidModule:XposedModule() {
 private val worker=Executors.newSingleThreadExecutor()
 private val states=WeakHashMap<View,WeakReference<IslandMotion>>()
 private val installed=java.util.Collections.newSetFromMap(java.util.IdentityHashMap<ClassLoader,Boolean>())
 @Volatile private var config=Config()
 private var failures=0
 private val uri=Uri.parse("content://com.hyperliquid.module.settings")
 override fun onPackageReady(param:PackageReadyParam) {
  if(param.packageName!="com.android.systemui")return
   runCatching {
    val c=param.classLoader.loadClass("com.android.systemui.statusbar.notification.DynamicIslandPluginController")
    val plugin=param.classLoader.loadClass("com.android.systemui.plugins.Plugin")
    val lifecycle=param.classLoader.loadClass("com.android.systemui.plugins.PluginLifecycleManager")
    val method=c.getDeclaredMethod("onPluginLoaded",plugin,Context::class.java,lifecycle)
    val hostContextField=c.getDeclaredField("context").apply { isAccessible=true }
    hook(method).intercept { chain ->
     val pluginContext=chain.getArg(1) as Context
     val context=hostContextField.get(chain.thisObject) as Context
     worker.execute { runCatching { install(pluginContext.classLoader,context) }.onFailure {
      error(it)
      report(context,"Модуль загружен, установка хуков не удалась: ${it.javaClass.simpleName}: ${it.message}")
     } }
     chain.proceed()
    }
    log(4,"HyperLiquid","Island loader observer installed; waiting for plugin")
   }.onFailure { error(it) }
 }
 private fun install(loader:ClassLoader,context:Context) {
  synchronized(installed) { if(installed.contains(loader))return }
  val background=loader.loadClass("miui.systemui.dynamicisland.DynamicIslandBackgroundView")
  val window=loader.loadClass("miui.systemui.dynamicisland.window.DynamicIslandWindowView")
  val draw=background.getDeclaredMethod("onDraw",Canvas::class.java)
  val touch=window.getDeclaredMethod("dispatchTouchEvent",MotionEvent::class.java)
  val fields=listOf("actualLeft","actualTop","actualWidth","actualHeight","backgroundAlpha").map { background.getDeclaredField(it).apply { isAccessible=true } }
  val drawable=background.getDeclaredField("drawable").apply {isAccessible=true}
  val stroke=background.getDeclaredField("stokeWidth").apply {isAccessible=true}
  refresh(context)
  hook(draw).intercept { chain ->
   if(!config.enabled || failures>=3) return@intercept chain.proceed()
   val view=chain.thisObject as View
   if(drawable.get(view)==null)return@intercept chain.proceed()
   val canvas=chain.getArg(0) as Canvas
   val save=canvas.save()
   val ok=runCatching {
    val state=states[view]?.get() ?: IslandMotion(view).also { states[view]=WeakReference(it) };state.config=config
    val inset=stroke.getInt(view)
    state.draw(canvas,(fields[0].getInt(view)-inset).toFloat(),(fields[1].getInt(view)-inset).toFloat(),(fields[2].getInt(view)+inset).toFloat(),(fields[3].getInt(view)+inset).toFloat(),fields[4].getFloat(view))
   }.onFailure { failures++;error(it) }.isSuccess
   canvas.restoreToCount(save)
   if(ok)null else chain.proceed()
  }
  hook(touch).intercept { chain ->
   val root=chain.thisObject as View; val event=chain.getArg(0) as MotionEvent
   runCatching {
    if(event.actionMasked==MotionEvent.ACTION_DOWN)worker.execute { refresh(context) }
    for((v,reference) in states) if(v.rootView===root.rootView){reference.get()?.let {state->state.config=config;state.touch(event)}}
   }.onFailure { failures++;error(it) }
   chain.proceed()
  }
  synchronized(installed){installed.add(loader)}
  val collapseStatus=runCatching { ExpandedCollapseHooks(this,loader,{config},{error(it)}).install(); "collapse hook installed" }
   .getOrElse {error(it); "collapse hook unavailable: ${it.javaClass.simpleName}"}
  report(context,"API $apiVersion: class and method lookup passed; background and gesture hooks installed; $collapseStatus. Device validation pending.")
 }
 private fun refresh(c:Context) {
  runCatching { config=Config.from(c.contentResolver.call(uri,"read",null,null)?:Bundle.EMPTY) }
   .onFailure { config=Config();error(it) }
 }
 private fun report(c:Context,status:String) {runCatching {c.contentResolver.call(uri,"report",null,Bundle().apply { putString("status",status) })}.onFailure {error(it)}}
 private fun error(t:Throwable) {log(6,"HyperLiquid",t.javaClass.simpleName+": "+t.message)}
}
