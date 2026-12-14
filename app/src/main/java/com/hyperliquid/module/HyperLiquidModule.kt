package com.hyperliquid.module

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import java.util.concurrent.Executors

class HyperLiquidModule:XposedModule() {
 private val worker=Executors.newSingleThreadExecutor()
 private val installed=java.util.Collections.newSetFromMap(java.util.IdentityHashMap<ClassLoader,Boolean>())
 @Volatile private var config=Config()
 private val uri=Uri.parse("content://com.hyperliquid.module.settings")
 private var recorder: RecorderIsland? = null
 override fun onPackageReady(param:PackageReadyParam) {
  if(param.packageName==RecorderProtocol.PACKAGE) {
   runCatching { installRecorderPanel(this,param.classLoader) }.onFailure { error(it) }
   return
  }
  if(param.packageName!="com.android.systemui")return
  runCatching { FullscreenReturnHooks(this,param.classLoader,{config},
   {log(4,"HyperLiquid",it)},{error(it)}).install() }.onFailure {error(it)}
   runCatching {
    val c=param.classLoader.loadClass("com.android.systemui.statusbar.notification.DynamicIslandPluginController")
    val plugin=param.classLoader.loadClass("com.android.systemui.plugins.Plugin")
    val lifecycle=param.classLoader.loadClass("com.android.systemui.plugins.PluginLifecycleManager")
    val method=c.getDeclaredMethod("onPluginLoaded",plugin,Context::class.java,lifecycle)
    val hostContextField=c.getDeclaredField("context").apply { isAccessible=true }
    hook(method).intercept { chain ->
     val instance=chain.getArg(0)!!
     val pluginContext=chain.getArg(1) as Context
     val context=hostContextField.get(chain.thisObject) as Context
     worker.execute { runCatching { install(pluginContext.classLoader,context) }.onFailure {
      error(it)
      report(context,"Модуль загружен, установка хуков не удалась: ${it.javaClass.simpleName}: ${it.message}")
     } }
     chain.proceed().also {
      android.os.Handler(android.os.Looper.getMainLooper()).post {
       runCatching {
        recorder?.close()
        recorder=RecorderIsland(context,instance,pluginContext.classLoader,{config},{error(it)}).also { it.register() }
       }.onFailure { error(it) }
      }
     }
    }
    log(4,"HyperLiquid","Island loader observer installed; waiting for plugin")
   }.onFailure { error(it) }
 }
 private fun install(loader:ClassLoader,context:Context) {
  synchronized(installed) { if(installed.contains(loader))return }
  val window=loader.loadClass("miui.systemui.dynamicisland.window.DynamicIslandWindowView")
  val touch=window.getDeclaredMethod("dispatchTouchEvent",MotionEvent::class.java)
  refresh(context)
  context.contentResolver.registerContentObserver(uri,true,object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
   override fun onChange(selfChange:Boolean) {worker.execute {refresh(context)}}
  })
  val observer=hook(touch).intercept { chain ->
   val event=chain.getArg(0) as MotionEvent
   if(event.actionMasked==MotionEvent.ACTION_DOWN) {
    worker.execute { refresh(context) }
   }
   chain.proceed()
  }
  try {
   runCatching {SideArrivalHooks(this,loader,{config},{log(4,"HyperLiquid",it)}).install()}.onFailure {error(it)}
   runCatching {SecondarySwipeHooks(this,loader,{config},{log(4,"HyperLiquid",it)}).install()}.onFailure {error(it)}
   IslandSpacingHooks(this,loader,{config},{status -> log(4,"HyperLiquid",status) },{error(it)}).install()
   IslandBridgeHooks(this,loader,{config},{status -> log(4,"HyperLiquid",status) },{error(it)}).install()
   val contentSync=CollapseContentSyncHooks(this,loader,{config},{status ->
    log(4,"HyperLiquid",status)
    worker.execute { report(context,status) }
   },{error(it)}).also { it.install() }
   BackgroundSyncHooks(this,loader,{config},{status ->
    log(4,"HyperLiquid",status)
    worker.execute { report(context,status) }
   },{error(it)}).install()
   val press=PressSpringHooks(this,loader,{config},{status -> log(4,"HyperLiquid",status) },{error(it)})
   press.install()
   NativeSpringHooks(this,loader,{config},{press.inGesture},{status ->
    log(4,"HyperLiquid",status)
    worker.execute { report(context,status) }
   },{error(it)}).install()
   ExpandedCollapseHooks(this,loader,{config},{error(it)},{status ->
    log(4,"HyperLiquid",status)
    worker.execute { report(context,"Native Xiaomi collapse hook\n$status") }
   },{contentSync.track(it)}).install()
  } catch(t:Throwable) {
   observer.unhook()
   throw t
  }
  synchronized(installed){installed.add(loader)}
 }
 private fun refresh(c:Context) {
  runCatching {
   config=Config.from(c.contentResolver.call(uri,"read",null,null)?:Bundle.EMPTY)
  }
   .onFailure { config=Config();error(it) }
 }
 private fun report(c:Context,status:String) {runCatching {c.contentResolver.call(uri,"report",null,Bundle().apply { putString("status",status) })}.onFailure {error(it)}}
 private fun error(t:Throwable) {
  val cause=(t as? java.lang.reflect.InvocationTargetException)?.targetException ?: t
  log(6,"HyperLiquid",cause.javaClass.simpleName+": "+cause.message,cause)
 }
}
