package com.hyperliquid.module

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.view.Choreographer
import android.view.SurfaceControl
import android.view.View
import io.github.libxposed.api.XposedModule
import java.util.IdentityHashMap
import java.util.WeakHashMap
import kotlin.math.*

/** Transfers the real launcher surfaces through Xiaomi's existing interruption protocol. */
class FullscreenReturnHooks(private val module:XposedModule,private val loader:ClassLoader,
    private val config:()->Config,private val trace:(String)->Unit,private val error:(Throwable)->Unit) {
    private val controller=loader.loadClass("com.android.systemui.statusbar.notification.DynamicIslandWindowAnimController")
    private val owner=loader.loadClass("com.android.systemui.statusbar.notification.DynamicIslandController")
    private val runner=loader.loadClass("com.android.systemui.statusbar.notification.DynamicIslandController\$onAppToRecent\$2")
    private val infoType=loader.loadClass("com.android.systemui.shared.notification.dynamicisland.DynamicIslandAnimInterruptInfo")
    private val stateType=loader.loadClass("com.android.systemui.statusbar.notification.DynamicIslandWindowAnimController\$DIWindowAnimState")
    private val delegateType=loader.loadClass("com.miui.systemui.recents.LauncherProxyServiceDelegate")
    private fun field(type:Class<*>,name:String)=type.getDeclaredField(name).apply {isAccessible=true}
    private val ownerField=field(runner,"this\$0")
    private val idField=field(runner,"\$r8\$classId")
    private val pkgField=field(runner,"\$pkg")
    private val uidField=field(runner,"\$uid")
    private val getController=owner.getDeclaredMethod("getOrCreateAnimController",Int::class.javaPrimitiveType,String::class.java)
    private val fields=listOf("mMainHandler","context","overviewProxyServiceLazy","packageName","interruptInfo","currentInterruptInfo",
        "mIsDynamicAnimInterruptBySystemUI","mIsHomeInterruptAnimRunning","mAnimState","dynamicWindowAnimator")
        .associateWith {field(controller,it)}
    private val infoFields=listOf("packageName","taskBounds","appSc","elementSc","centerX","centerY","width","height","alpha",
        "centerXVelocity","centerYVelocity","widthVelocity","heightVelocity","radiusRatio").associateWith {field(infoType,it)}
    private val compactState=stateType.getDeclaredField("NORMAL_INTERRUPT_TO_ISLAND").get(null)
    private val removeHome=controller.getDeclaredMethod("removeHomeAnimStatusTimeoutTask\$packages__apps__MiuiSystemUI__packages__SystemUI__miuiModules__Notification__android_common__MiuiNotification")
    private val complete=controller.getDeclaredMethod("onAnimComplete")
    private val hide=controller.getDeclaredMethod("updateElementSurface",Int::class.javaPrimitiveType,Boolean::class.javaPrimitiveType)
    private val status=controller.getDeclaredMethod("sendWindowAnimStatusToPlugin\$default",controller,String::class.java,
        Boolean::class.javaPrimitiveType,Boolean::class.javaPrimitiveType,String::class.java,String::class.java,
        java.lang.Boolean::class.java,Int::class.javaPrimitiveType)
    private val request=delegateType.getDeclaredMethod("onDynamicAnimInterruptBySystemUI")
    private val release=delegateType.getDeclaredMethod("finishDynamicIslandInterruptAnim")
    private val finish=controller.getDeclaredMethod("onDynamicIslandAnimFinish",String::class.java,Boolean::class.javaPrimitiveType)
    private val corner=SurfaceControl.Transaction::class.java.getDeclaredMethod("setCornerRadius",SurfaceControl::class.java,Float::class.javaPrimitiveType,Float::class.javaPrimitiveType)
    // These platform APIs execute only inside injected SystemUI, never in the settings app.
    @android.annotation.SuppressLint("BlockedPrivateApi")
    private val effectLayer=SurfaceControl.Builder::class.java.getDeclaredMethod("setEffectLayer")
    @android.annotation.SuppressLint("BlockedPrivateApi")
    private val backgroundBlur=SurfaceControl.Transaction::class.java.getDeclaredMethod("setBackgroundBlurRadius",SurfaceControl::class.java,Int::class.javaPrimitiveType)
    private val shadow=SurfaceControl.Transaction::class.java.getDeclaredMethod("setShadowSettings",SurfaceControl::class.java,
        Float::class.javaPrimitiveType,FloatArray::class.java,Float::class.javaPrimitiveType,Float::class.javaPrimitiveType,
        Float::class.javaPrimitiveType,Int::class.javaPrimitiveType)
    private val shadowColor=floatArrayOf(0f,0f,0f,.50f)
    private val targets=java.util.Collections.synchronizedMap(WeakHashMap<Any,Pair<Rect,Long>>())
    private val hiddenHosts=WeakHashMap<Any,Pair<View,Float>>()
    private val surfaceUtils=loader.loadClass("com.android.systemui.statusbar.notification.utils.SurfaceViewHostUtils")
    private val surfaceInstance=field(surfaceUtils,"instance")
    private val surfaceMap=field(surfaceUtils,"mElementMap")
    private val hostContainer=field(loader.loadClass("com.android.systemui.statusbar.notification.utils.ElementSurfaceModel"),"mViewHostContainer")
    private val pending=IdentityHashMap<Any,Pending>()
    private class Pending(val target:Rect,val handler:Handler,val delegate:Any,val existingPrimary:Boolean) {
        var scene:Scene?=null
    }
    private class Scene(val app:SurfaceControl,val element:SurfaceControl,val info:Any,val motion:WindowReturnMotion,
        val crop:Rect,val initialAlpha:Float,val radius:Float,val blur:Boolean,val started:Long) {
        var callback:Choreographer.FrameCallback?=null
        var previous=started
        var frames=0
        var finishing=false
        var arrivalSent=false
        var first:NativeIslandSlots.First?=null
        var blurSurface:SurfaceControl?=null
        val blurHalo=ArrayList<SurfaceControl>(3)
    }
    private val animatorFields=listOf("animCenterX","animCenterY","animWidth","animHeight","animAlpha","animRadiusRatio")
        .associateWith {field(loader.loadClass("com.android.systemui.statusbar.notification.DynamicWindowAnimator"),it)}
    private fun syncAnimator(c:Any,info:Any) {
        val a=read(c,"dynamicWindowAnimator")!!
        for((property,key) in listOf("animCenterX" to "centerX","animCenterY" to "centerY","animWidth" to "width",
            "animHeight" to "height","animAlpha" to "alpha","animRadiusRatio" to "radiusRatio"))
            animatorFields.getValue(property).setFloat(a,number(info,key).toFloat())
    }
    private fun read(c:Any,name:String)=fields.getValue(name).get(c)
    private fun write(c:Any,name:String,value:Any?)=fields.getValue(name).set(c,value)
    private fun number(info:Any,name:String)=infoFields.getValue(name).getFloat(info).toDouble()
    private val lazyGet=loader.loadClass("dagger.Lazy").getDeclaredMethod("get")
    private fun delegate(c:Any):Any {
        val lazy=read(c,"overviewProxyServiceLazy")!!
        return lazyGet.invoke(lazy)!!
    }
    fun install() {
        module.hook(hide).intercept {chain ->
            if(chain.getArg(1)==true) hiddenHosts.remove(chain.thisObject)?.let {(view,alpha)->view.alpha=alpha}
            chain.proceed()
        }
        module.hook(status).intercept {chain ->
            val action=chain.getArg(1) as? String
            val c=chain.getArg(0)!!
            val name=read(c,"packageName") as String
            if(action=="open_app_start" && config().enabled && config().windowReturn)
                NativeIslandSlots.opening(name)
            if(config().enabled && config().windowReturn && chain.getArg(2)!=true && action in listOf("request_close_position","close_app_start"))
                NativeIslandSlots.beginReturn(name)
            val result=chain.proceed()
            if(action=="anim_finished" || action=="open_app_start") NativeIslandSlots.endReturn(name)
            if(chain.getArg(1)=="request_close_position" && chain.getArg(2)!=true) {
                val target=(result as? Bundle)?.getParcelable("position",Rect::class.java)
                if(target!=null && !target.isEmpty) {
                    targets[chain.getArg(0)!!]=Rect(target) to System.nanoTime()
                    trace("windowReturn cached target=$target")
                }
            }
            result
        }
        val callback=owner.getDeclaredMethod("onDynamicPluginCallback",String::class.java,Bundle::class.java)
        module.hook(callback).intercept {chain ->
            val bundle=chain.getArg(1) as? Bundle
            val name=bundle?.getString("miui.pkg.name")
            if(chain.getArg(0)=="onDynamicPluginCallback_alreadyCloseAppEnd" && name!=null &&
                pending.any {(c,p)->p.scene!=null && read(c,"packageName")==name}) {
                trace("windowReturn deferred native early completion pkg=$name")
                null
            } else chain.proceed()
        }
        val update=loader.loadClass("com.android.systemui.statusbar.notification.utils.ElementSurfaceModel\$getElementSurfaceTransitionInfo\$1")
            .getDeclaredMethod("updateSurfaceInfo",String::class.java,loader.loadClass("android.app.ElementSurfaceTransition\$ElementSurfaceInfo"))
        trace("windowReturn target caller deopt=${module.deoptimize(update)}")
        val run=runner.getDeclaredMethod("run")
        module.hook(run).intercept {chain ->
            val task=chain.thisObject!!;val id=idField.getInt(task)
            val payload=pkgField.get(task)
            val name=if(id==9 && payload!=null) infoFields.getValue("packageName").get(payload) as? String else payload as? String
            val c=if(name!=null && id in listOf(2,3,4,9)) getController.invoke(ownerField.get(task),uidField.getInt(task),name) else null
            if(id==9 && c!=null && payload!=null && pending.containsKey(c)) {
                val accepted=runCatching {start(c,payload)}.onFailure {error(it);cleanup(c,false)}.getOrDefault(false)
                if(accepted) return@intercept null
                cleanup(c,false)
            }
            // Launcher completion during a transferred animation must not hide our surfaces.
            if(id==2 && c!=null && pending[c]?.scene!=null) return@intercept null
            if(id==4 && c!=null && pending.containsKey(c)) cleanup(c,false)
            val result=chain.proceed()
            if(id==3 && c!=null) runCatching {arm(c)}.onFailure(error)
            result
        }
        module.hook(controller.getDeclaredMethod("executeHomeInterruptToExpandAnim",Rect::class.java)).intercept {chain ->
            cleanup(chain.thisObject!!,false)
            chain.proceed()
        }
        trace("windowReturn installed: launcher interruption, uniform scale, effect-layer blur and outer shadow; no overlay")
    }
    private fun arm(c:Any) {
        val settings=config()
        if(!settings.enabled || !settings.windowReturn || pending.containsKey(c)) return
        val context=read(c,"context") as Context
        if(context.resources.configuration.orientation!=Configuration.ORIENTATION_PORTRAIT ||
            context.resources.configuration.smallestScreenWidthDp>=600) return
        val cached=targets.remove(c) ?: return
        if((System.nanoTime()-cached.second)/1e9>2.0) return
        val primary=NativeIslandSlots.otherPrimary(read(c,"packageName") as String)
        val target=primary ?: cached.first
        if(target.isEmpty || target.height()>context.resources.displayMetrics.heightPixels*.15) return
        val h=read(c,"mMainHandler") as Handler
        val p=Pending(Rect(target),h,delegate(c),primary!=null);pending[c]=p
        write(c,"mIsDynamicAnimInterruptBySystemUI",true)
        write(c,"mIsHomeInterruptAnimRunning",true)
        try {request.invoke(p.delegate)} catch(t:Throwable) {pending.remove(c);write(c,"mIsDynamicAnimInterruptBySystemUI",false);write(c,"mIsHomeInterruptAnimRunning",false);throw t}
        trace("windowReturn requested pkg=${read(c,"packageName")} target=$target")
        h.postDelayed({if(pending[c]===p && p.scene==null) {
            trace("windowReturn handoff timeout; finishing native transition")
            cleanup(c,true)
        }},500)
    }
    private fun start(c:Any,info:Any):Boolean {
        val p=pending[c] ?: return false
        val app=infoFields.getValue("appSc").get(info) as? SurfaceControl ?: return false
        val element=infoFields.getValue("elementSc").get(info) as? SurfaceControl ?: return false
        val bounds=infoFields.getValue("taskBounds").get(info) as? Rect ?: return false
        val width=number(info,"width");val height=number(info,"height")
        if(!app.isValid || !element.isValid || bounds.isEmpty || width<=1 || height<=1) return false
        val scale=width/bounds.width()
        val cropHeight=(height/scale).roundToInt().coerceIn(1,bounds.height())
        val settings=config()
        val motion=WindowReturnMotion(bounds.width().toDouble(),cropHeight.toDouble(),number(info,"centerX"),number(info,"centerY"),scale,
            number(info,"centerXVelocity"),number(info,"centerYVelocity"),number(info,"widthVelocity")/bounds.width(),
            p.target.exactCenterX().toDouble(),p.target.exactCenterY().toDouble(),p.target.width().toDouble(),p.target.height().toDouble(),
            SpringParameters(settings.mass,settings.stiffness,2*settings.damping*sqrt(settings.stiffness*settings.mass)),waitForPosition=!p.existingPrimary,sideArrivalAdvance=settings.sideArrivalAdvance.toDouble())
        val radius=(number(info,"radiusRatio")*hypot(width,height)/scale).toFloat()
        val scene=Scene(app,element,info,motion,Rect(0,0,bounds.width(),cropHeight),number(info,"alpha").toFloat().coerceIn(0f,1f),radius,settings.windowBlur,System.nanoTime())
        p.scene=scene
        if(scene.blur) {
            val builder=SurfaceControl.Builder().setName("HyperLiquid window blur").setParent(app).setHidden(false)
            effectLayer.invoke(builder)
            scene.blurSurface=builder.build()
            repeat(3) {i ->
                val halo=SurfaceControl.Builder().setName("HyperLiquid window halo $i").setParent(app).setHidden(false)
                effectLayer.invoke(halo);scene.blurHalo+=halo.build()
            }
        }
        write(c,"interruptInfo",info);write(c,"currentInterruptInfo",info)
        write(c,"mAnimState",compactState);removeHome.invoke(c);syncAnimator(c,info)
        trace("windowReturn received pkg=${read(c,"packageName")} start=${width}x$height target=${p.target} blur=${scene.blurSurface!=null} backend=window-effect-layer")
        val choreographer=Choreographer.getInstance()
        scene.callback=Choreographer.FrameCallback {time ->
            if(pending[c]!==p || p.scene!==scene) return@FrameCallback
            runCatching {
                val dt=((time-scene.previous)/1e9).coerceAtLeast(0.0);scene.previous=time
                if(!config().enabled || !config().windowReturn || !app.isValid || !element.isValid) {cleanup(c,true);return@runCatching}
                val f=motion.step(dt,p.existingPrimary || scene.first?.drawn==true)
                val w=motion.sourceWidth*f.scale;val h=motion.sourceHeight*f.scale
                val x=(f.x-w/2).toFloat();val y=(f.y-h/2).toFloat()
                SurfaceControl.Transaction().use {t ->
                    t.setPosition(app,x,y).setScale(app,f.scale.toFloat(),f.scale.toFloat()).setCrop(app,scene.crop).setAlpha(app,(scene.initialAlpha*f.alpha).toFloat())
                    corner.invoke(t,app,scene.radius,scene.radius)
                    scene.blurSurface?.let {layer ->
                        val progress=f.blur/32f
                        val outerPad=(56*progress/f.scale).roundToInt().coerceIn(0,1400)
                        t.setCrop(app,Rect(scene.crop).apply {inset(-outerPad,-outerPad)})
                        scene.blurHalo.forEachIndexed {i,haloLayer ->
                            val pad=(outerPad*(1f-i*.25f)).roundToInt()
                            t.setCrop(haloLayer,Rect(scene.crop).apply {inset(-pad,-pad)})
                                .setLayer(haloLayer,Int.MAX_VALUE-3+i).setAlpha(haloLayer,.12f+i*.14f)
                            corner.invoke(t,haloLayer,scene.radius+pad,scene.radius+pad)
                            backgroundBlur.invoke(t,haloLayer,(56*progress).roundToInt())
                        }
                        t.setCrop(layer,scene.crop).setLayer(layer,Int.MAX_VALUE).setAlpha(layer,1f)
                        corner.invoke(t,layer,scene.radius,scene.radius)
                        backgroundBlur.invoke(t,layer,f.blur)
                        val halo=(2.0*f.blur/f.scale).toFloat().coerceIn(0f,600f)
                        shadow.invoke(t,app,halo,shadowColor,0f,0f,halo*.55f,1)
                    }
                    t.setPosition(element,x,y).setScale(element,f.scale.toFloat(),f.scale.toFloat())
                        .setCrop(element,scene.crop).setAlpha(element,0f)
                    corner.invoke(t,element,scene.radius,scene.radius)
                    t.apply()
                }
                fun value(name:String,v:Double)=infoFields.getValue(name).setFloat(info,v.toFloat())
                value("centerX",f.x);value("centerY",f.y);value("width",w);value("height",h)
                value("centerXVelocity",f.vx);value("centerYVelocity",f.vy)
                value("widthVelocity",f.scaleVelocity*motion.sourceWidth);value("heightVelocity",f.scaleVelocity*motion.sourceHeight)
                value("alpha",scene.initialAlpha*f.alpha)
                syncAnimator(c,info)
                if(!scene.arrivalSent && motion.readyForArrival(f)) {
                    scene.arrivalSent=true
                    val pkg=read(c,"packageName") as String
                    if(!p.existingPrimary) {
                        scene.first=NativeIslandSlots.First(pkg)
                        NativeIslandSlots.first=scene.first
                    } else NativeIslandSlots.first=null
                    NativeIslandSlots.landing(pkg,p.existingPrimary)
                    status.invoke(null,c,"close_app_end",false,true,null,"HyperLiquid early side arrival",false,42)
                    if(p.existingPrimary) NativeIslandSlots.impact()
                    trace("windowReturn arrival occupied=${p.existingPrimary} alpha=${f.alpha}")
                }
                scene.frames++
                if(motion.complete() || (time-scene.started)/1e9>max(3.0,CollapseGeometry.springResponse(settings.stiffness,settings.mass)*8.0)) {
                    trace("windowReturn complete frames=${scene.frames} scale=${f.scale} alpha=${f.alpha}")
                    cleanup(c,true)
                } else choreographer.postFrameCallback(scene.callback!!)
            }.onFailure {error(it);cleanup(c,true)}
        }
        choreographer.postFrameCallback(scene.callback!!)
        return true
    }
    private fun cleanup(c:Any,finishNative:Boolean) {
        val p=pending[c] ?: return
        val scene=p.scene
        if(scene?.finishing==true) {if(!finishNative) pending.remove(c);return}
        if(!finishNative && NativeIslandSlots.first===scene?.first) NativeIslandSlots.first=null
        scene?.finishing=true
        scene?.callback?.let {Choreographer.getInstance().removeFrameCallback(it)}
        if(scene!=null && scene.app.isValid) runCatching {SurfaceControl.Transaction().use {t ->
            shadow.invoke(t,scene.app,0f,shadowColor,0f,0f,0f,1);t.apply()
        }}.onFailure(error)
        scene?.blurSurface?.let {layer ->
            scene.blurSurface=null
            runCatching {
                if(layer.isValid) SurfaceControl.Transaction().use {t ->
                    backgroundBlur.invoke(t,layer,0)
                    t.setVisibility(layer,false).reparent(layer,null).apply()
                }
            }.onFailure(error)
            layer.release()
        }
        scene?.blurHalo?.forEach {layer ->
            runCatching {if(layer.isValid) SurfaceControl.Transaction().use {t ->
                backgroundBlur.invoke(t,layer,0);t.setVisibility(layer,false).reparent(layer,null).apply()
            }}.onFailure(error)
            layer.release()
        }
        scene?.blurHalo?.clear()
        fun finishHandoff() {
            if(pending.remove(c)!==p) return
            runCatching {
                if(scene!=null) complete.invoke(c) else {
                    release.invoke(p.delegate)
                    finish.invoke(c,"HyperLiquid handoff timeout",false)
                }
                write(c,"mIsDynamicAnimInterruptBySystemUI",false);write(c,"mIsHomeInterruptAnimRunning",false)
            }.onFailure(error)
        }
        runCatching {
            if(!finishNative) {
                pending.remove(c)
                return
            }
            // Commit the native parent hide BEFORE asking Rust to reparent its child.
            // Otherwise a full-screen fake island/album cover can flash for one frame.
            hide.invoke(c,0,false)
            if(scene==null) {finishHandoff();return}
            fun commitHidden() {
                SurfaceControl.Transaction().use {t ->
                    if(scene.app.isValid) t.setAlpha(scene.app,0f)
                    if(scene.element.isValid) t.setAlpha(scene.element,0f).setVisibility(scene.element,false)
                    t.addTransactionCommittedListener(java.util.concurrent.Executor {p.handler.post(it)},
                        SurfaceControl.TransactionCommittedListener {finishHandoff()})
                    t.apply()
                }
            }
            val utils=surfaceInstance.get(null)
            val model=(utils?.let {surfaceMap.get(it)} as? Map<*,*>)?.get(read(c,"packageName"))
            val host=model?.let {hostContainer.get(it)} as? View
            if(host!=null && host.isAttachedToWindow && host.isHardwareAccelerated) {
                hiddenHosts.putIfAbsent(c,host to host.alpha)
                host.alpha=0f
                var submitted=false
                val ready=Runnable {if(!submitted) {submitted=true;runCatching {commitHidden()}.onFailure {error(it);finishHandoff()}}}
                host.viewTreeObserver.registerFrameCommitCallback {p.handler.post(ready)}
                host.invalidate()
                p.handler.postDelayed(ready,120)
            } else commitHidden()
        }.onFailure {error(it);finishHandoff()}
    }
}
