package com.hyperliquid.module

import android.app.BroadcastOptions
import android.content.Intent
import android.os.*
import android.view.View
import android.view.WindowManager
import android.widget.Chronometer
import io.github.libxposed.api.XposedModule

internal fun installRecorderPanel(module: XposedModule, loader: ClassLoader) {
    val type = loader.loadClass("j0.i")
    val attach = type.getDeclaredMethod("onAttachedToWindow")
    val status = type.getDeclaredMethod("getCurrentStatus")
    val params = type.getDeclaredMethod("getFloatWindowParams")
    module.hook(attach).intercept { chain ->
        chain.proceed().also {
            runCatching {
                val view = chain.thisObject as View
                val lp = params.invoke(view) as WindowManager.LayoutParams
                if (lp.type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) {
                    RecorderPanel(view, lp) { status.invoke(view) as Int }.attach()
                }
            }.onFailure { module.log(5,"HyperLiquid","Recorder panel unavailable",it) }
        }
    }
    module.log(4,"HyperLiquid","Recorder panel hook installed")
    RecorderMuxer.install(module)
}

private class RecorderPanel(
    private val view: View,
    private val params: WindowManager.LayoutParams,
    private val status: () -> Int,
) : View.OnAttachStateChangeListener, Runnable {
    private val context = view.context
    private val wm = context.getSystemService(WindowManager::class.java)
    private val hostUid = context.packageManager.getApplicationInfo(RecorderProtocol.HOST,0).uid
    private val handler = Handler(Looper.getMainLooper())
    private val buttons = listOf("screen_record_switch","recorder_timer")
        .associateWith { name ->
            requireNotNull(view.findViewById<View>(view.resources.getIdentifier(name,"id",RecorderProtocol.PACKAGE)))
        }
    private val timer = buttons.getValue("recorder_timer") as Chronometer
    private var hidden = false
    private var originalAlpha = 1f
    private var lastClick = -1000L
    private val fallback = Runnable { restore() }
    private val endpoint = Messenger(Handler(Looper.getMainLooper()) { msg ->
        if (msg.sendingUid == hostUid && view.isAttachedToWindow) {
            runCatching {
                when (msg.what) {
                    RecorderProtocol.ACK -> {
                        if (msg.arg1 == 2 && status() == 2) {
                            handler.removeCallbacks(fallback)
                            handler.postDelayed(fallback, 2400)
                            if (!hidden && params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE == 0) {
                                originalAlpha = params.alpha
                                hidden = true
                                params.alpha = 0f
                                params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                wm.updateViewLayout(view,params)
                            }
                        }
                    }
                    RecorderProtocol.RESTORE -> restore()
                    RecorderProtocol.PAUSE, RecorderProtocol.RESUME -> {
                        if (status() == 2 && msg.arg1 == 2) {
                            val timeline = RecorderMuxer.current
                            if (msg.what == RecorderProtocol.PAUSE) timeline?.pause(SystemClock.elapsedRealtime())
                            else timeline?.resume()
                            handler.removeCallbacks(this)
                            handler.post(this)
                        }
                    }
                    else -> {
                        val state = status()
                        val key = RecorderProtocol.button(msg.what, state == 2)
                        if (key != null && msg.arg1 == state && SystemClock.uptimeMillis() - lastClick > 450) {
                            val button = buttons.getValue(key)
                            if (button.isEnabled && button.visibility == View.VISIBLE) {
                                lastClick = SystemClock.uptimeMillis()
                                button.performClick()
                                handler.removeCallbacks(this)
                                handler.postDelayed(this, 100)
                            }
                        }
                    }
                }
            }.onFailure { restore() }
        }
        true
    })

    private fun restore() {
        if (!hidden) return
        params.alpha = originalAlpha
        params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { if (view.isAttachedToWindow) wm.updateViewLayout(view,params) }.onSuccess { hidden = false }
    }

    fun attach() {
        view.addOnAttachStateChangeListener(this)
        handler.post(this)
    }

    private fun publish(state: Int) {
        val timeline = if (state == 2) RecorderMuxer.current else null
        val intent = Intent(RecorderProtocol.ACTION).setPackage(RecorderProtocol.HOST)
            .addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY)
            .putExtra("panel",endpoint).putExtra("state",state)
            .putExtra("base",timer.base + (timeline?.excludedMs ?: 0L))
            .putExtra("pausedAt",timeline?.pausedAt ?: 0L)
            .putExtra("canPause",timeline != null)
        context.sendBroadcast(intent, null, BroadcastOptions.makeBasic().setShareIdentityEnabled(true).toBundle())
    }

    private var published = false
    override fun run() {
        if (!view.isAttachedToWindow) return
        runCatching {
            val state = status()
            if (state != 2) restore()
            if (state == 2 || published) publish(state)
            published = state == 2
        }.onFailure { restore() }
        handler.postDelayed(this, if (RecorderMuxer.current?.waitingForSync == true) 150 else 900)
    }

    override fun onViewAttachedToWindow(v: View) = Unit
    override fun onViewDetachedFromWindow(v: View) {
        handler.removeCallbacks(this)
        handler.removeCallbacks(fallback)
        view.removeOnAttachStateChangeListener(this)
        restore()
        runCatching { publish(-1) }
    }
}
