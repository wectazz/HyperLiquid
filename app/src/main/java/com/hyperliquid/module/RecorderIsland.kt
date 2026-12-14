package com.hyperliquid.module

import android.app.KeyguardManager
import android.content.*
import android.graphics.*
import android.graphics.drawable.Icon
import android.os.*
import android.view.*
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.widget.*
import com.hyperliquid.module.RecorderProtocol as Rec

/** Lives in SystemUI. Only Xiaomi's recorder can publish a live panel handle. */
internal class RecorderIsland(
    private val context: Context, plugin: Any, private val loader: ClassLoader,
    private val config: () -> Config, private val error: (Throwable) -> Unit,
) : BroadcastReceiver() {
    private val creator = plugin.javaClass.getMethod("getWindowViewCreator").invoke(plugin)!!
    private val getWindow = creator.javaClass.getMethod("getWindowView")
    private val createWindow = creator.javaClass.getMethod("createView")
    private val dataType = loader.loadClass("com.android.systemui.plugins.miui.dynamicisland.DynamicIslandData")
    private val api = loader.loadClass("com.android.systemui.plugins.miui.dynamicisland.DynamicIslandContent")
    private val add = api.getMethod("addDynamicIslandView",dataType,Boolean::class.javaPrimitiveType)
    private val update = api.getMethod("updateDynamicIslandView",dataType,Boolean::class.javaPrimitiveType)
    private val remove = api.getMethod("removeDynamicIslandView",String::class.java)
    private val windowType = getWindow.returnType
    private val slots = listOf("Expanded","BigIsland","SmallIsland").map { windowType.getMethod("getCurrent${it}State") }
    private val content = slots.first().returnType
    private val current = content.getMethod("getCurrentIslandData")
    private val keyOf = dataType.getMethod("getKey")
    private val key = "hyperliquid.screenrecorder"
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { clear() }
    private var panel: Messenger? = null
    private var controller: Any? = null
    private var state = -1
    private var base = 0L
    private var pausedAt = 0L
    private var canPause = false
    private val paused get() = pausedAt > 0L
    private fun elapsed() = Rec.elapsed(base,if (paused) pausedAt else SystemClock.elapsedRealtime())
    private val pulses = java.util.WeakHashMap<ImageView,Animation>()

    private fun stopPulses() {
        pulses.forEach { (view,animation) -> if (view.animation === animation) view.clearAnimation() }
        pulses.clear()
    }
    private val lock = context.getSystemService(KeyguardManager::class.java)
    private val ru get() = context.resources.configuration.locales[0].language == "ru"
    private val active get() = state == 2

    fun register() {
        context.registerReceiver(this,IntentFilter(Rec.ACTION),Context.RECEIVER_EXPORTED)
        android.util.Log.i("HyperLiquid","Recorder island receiver ready")
    }

    fun close() {
        context.unregisterReceiver(this)
        clear()
    }

    private fun send(command: Int) {
        runCatching { panel?.send(Message.obtain(null,command,state,0)) }.onFailure(error)
    }

    private fun clear() {
        stopPulses()
        handler.removeCallbacks(timeout)
        send(Rec.RESTORE)
        panel = null
        state = -1
        val old = controller
        controller = null
        if (old != null) runCatching { remove.invoke(old,key) }.onFailure(error)
    }

    override fun onReceive(c: Context, intent: Intent) {
        if (intent.action != Rec.ACTION || sentFromPackage != Rec.PACKAGE) return
        runCatching {
            if (sentFromUid != context.packageManager.getApplicationInfo(Rec.PACKAGE,0).uid) return
            val remote = intent.getParcelableExtra("panel",Messenger::class.java) ?: return
            val next = intent.getIntExtra("state",-1)
            val settings = config()
            if (!settings.enabled || !settings.recorderIsland || next != 2) {
                if (remote == panel) clear()
                return
            }
            handler.removeCallbacks(timeout)
            handler.postDelayed(timeout,3100)
            val pause = intent.getLongExtra("pausedAt",0)
            val supported = intent.getBooleanExtra("canPause",false)
            val changed = panel != remote || state != next || pause != pausedAt || supported != canPause
            if (changed) stopPulses()
            pausedAt = pause
            canPause = supported
            panel = remote
            state = next
            val now = SystemClock.elapsedRealtime()
            val started = intent.getLongExtra("base",0)
            if (changed || started in 1..now) base = if (started in 1..now) started else now
            val host = getWindow.invoke(creator)?.let { windowType.getMethod("getWindowViewController").invoke(it) }
                ?: createWindow.invoke(creator) ?: return
            if (changed || host !== controller) {
                val method = if (host === controller) update else add
                val data = makeData(remote,next)
                method.invoke(host,data,false)
                controller = host
                android.util.Log.i("HyperLiquid","Recorder island ${method.name} state=$state canPause=$canPause paused=$paused")
            }
            val window = getWindow.invoke(creator) as? View ?: return
            val visible = slots.any { slot ->
                val body = slot.invoke(window) as? View ?: return@any false
                val data = current.invoke(body) ?: return@any false
                if (keyOf.invoke(data) != key || !body.isShown || body.alpha < .1f ||
                    !body.getGlobalVisibleRect(Rect())) return@any false
                if (active) {
                    pulseIndicator(content.getMethod("getBigIslandView").invoke(body) as? View)
                    pulseIndicator(content.getMethod("getSmallIslandView").invoke(body) as? View)
                }
                true
            }
            if (visible && !lock.isKeyguardLocked) send(Rec.ACK) else send(Rec.RESTORE)
        }.onFailure { clear(); error(it) }
    }

    private fun pulseIndicator(view: View?) {
        when (view) {
            is ImageView -> if (!paused && view.isShown && view.drawable != null &&
                (view.animation == null || view.animation?.hasEnded() == true)) {
                val pulse = AlphaAnimation(1f,.32f).apply {
                    duration = 580
                    repeatCount = Animation.INFINITE
                    repeatMode = Animation.REVERSE
                }
                pulses[view] = pulse
                view.startAnimation(pulse)
            }
            is ViewGroup -> for (i in 0 until view.childCount) pulseIndicator(view.getChildAt(i))
        }
    }

    private fun makeData(remote: Messenger, mode: Int): Any {
        // Match DeskClock's stopwatch contract. Xiaomi owns ticks, sizing and cutout padding.
        val now = System.currentTimeMillis()
        val duration = ((if (paused) pausedAt else SystemClock.elapsedRealtime()) - base).coerceAtLeast(0)
        val type = if (paused) 2 else 1
        val image = Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255,60,67) }
        Canvas(image).drawCircle(48f,48f,39f,paint)
        val icon = Icon.createWithBitmap(image)
        val pic = """{"type":1,"pic":"miui.focus.pic_recorder"}"""
        val ticker = """{"islandProperty":2,"expandedTime":8,"highlightColor":"#FF333B","clickDirectIntent":false,
            "bigIslandArea":{"imageTextInfoLeft":{"type":1,"picInfo":$pic},
            "sameWidthDigitInfo":{"timerInfo":{"timerType":$type,"timerWhen":${now-duration},"timerSystemCurrent":$now}}},
            "smallIslandArea":{"picInfo":$pic}}"""
        val extras = Bundle().apply {
            putInt("timerType",type)
            putLong("timerWhen",now-duration)
            putLong("timerSystemCurrent",now)
            putString("miui.pkg.name",Rec.PACKAGE)
            putString("miui.source.pkg",Rec.PACKAGE)
            putInt("miui.user.id",windowType.getMethod("getCurrentUserId").invoke(getWindow.invoke(creator)) as Int)
            putBundle("miui.focus.pics",Bundle().apply { putParcelable("miui.focus.pic_recorder",icon) })
        }
        return dataType.getConstructor().newInstance().also { data ->
            dataType.getMethod("setKey",String::class.java).invoke(data,key)
            dataType.getMethod("setExtras",Bundle::class.java).invoke(data,extras)
            dataType.getMethod("setTickerData",String::class.java).invoke(data,ticker)
            dataType.getMethod("setView",View::class.java).invoke(data,card(remote,mode,true))
            dataType.getMethod("setFakeView",View::class.java).invoke(data,card(remote,mode,false))
        }
    }

    private fun card(remote: Messenger, mode: Int, interactive: Boolean): View {
        fun dp(n: Int) = (context.resources.displayMetrics.density*n).toInt()
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20),dp(16),dp(16),dp(16))
            layoutParams = FrameLayout.LayoutParams(-1,-2)
            // The native expanded container supplies glass and its opaque fallback.
            background = null
        }
        val accent = if (paused) 0xffffb340.toInt() else 0xffff424b.toInt()
        root.addView(View(context).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(accent)
            }
        },LinearLayout.LayoutParams(dp(18),dp(18)).apply { marginEnd = dp(12) })
        val details = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        root.addView(details,LinearLayout.LayoutParams(0,-2,1f))
        details.addView(TextView(context).apply {
            text = if (paused) { if (ru) "На паузе" else "Paused" }
                else if (ru) "Запись экрана" else "Screen recording"
            setTextColor(Color.WHITE)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 15f
        })
        details.addView(Chronometer(context).apply {
            base = this@RecorderIsland.base
            setTextColor(Color.WHITE)
            textSize = 28f
            setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
            fontFeatureSettings = "tnum"
            if (paused) text = elapsed() else start()
        })
        val plugin = (getWindow.invoke(creator) as View).context
        val icons = runCatching {
            val holder = loader.loadClass("miui.systemui.notification.focus.moduleV3.ModuleButtonViewHolder")
            holder.getDeclaredField("ACTIONS_RESOURCE_MAP").apply { isAccessible = true }.get(null) as Map<*,*>
        }.getOrNull()
        fun action(command: Int, name: String, description: String, symbol: String) {
            // The native close selector includes a solid disc in dark mode.
            val drawable = if (command == Rec.STOP) object : android.graphics.drawable.Drawable() {
                private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    strokeCap = Paint.Cap.ROUND
                }
                override fun draw(canvas: Canvas) {
                    val x = bounds.exactCenterX()
                    val y = bounds.exactCenterY()
                    val size = minOf(bounds.width(), bounds.height())
                    val r = size * .127f
                    stroke.strokeWidth = size * .0625f
                    canvas.drawLine(x-r,y-r,x+r,y+r,stroke)
                    canvas.drawLine(x-r,y+r,x+r,y-r,stroke)
                }
                override fun setAlpha(alpha: Int) { stroke.alpha = alpha; invalidateSelf() }
                override fun setColorFilter(filter: ColorFilter?) { stroke.colorFilter = filter; invalidateSelf() }
                @Deprecated("Deprecated in Android")
                override fun getOpacity() = PixelFormat.TRANSLUCENT
            } else runCatching { plugin.getDrawable(icons?.get(name) as Int)?.mutate() }.getOrNull()
            val button = if (drawable != null) ImageButton(context).apply {
                setPadding(0,0,0,0)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(drawable)
                if (command != Rec.STOP) setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
            } else TextView(context).apply {
                text = symbol
                gravity = Gravity.CENTER
                textSize = 24f
                setTextColor(Color.WHITE)
            }
            // Let the expanded card's live Xiaomi blur show through both controls.
            button.background = android.graphics.drawable.StateListDrawable().apply {
                fun circle(color: Int) = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(color)
                }
                addState(intArrayOf(android.R.attr.state_pressed),circle(0x38ffffff))
                addState(intArrayOf(),circle(0x1cffffff))
            }
            button.contentDescription = description
            if (interactive) button.setOnClickListener {
                if (remote == panel && mode == state && !lock.isKeyguardLocked && config().enabled && config().recorderIsland) {
                    android.util.Log.i("HyperLiquid","Recorder action $name")
                    send(command)
                }
            }
            root.addView(button,LinearLayout.LayoutParams(dp(52),dp(52)).apply { marginStart = dp(10) })
            if (interactive) button.addOnLayoutChangeListener { _,l,t,r,b,_,_,_,_ ->
                android.util.Log.i("HyperLiquid","Recorder $name icon=${drawable!=null} bounds=$l,$t,$r,$b")
            }
        }
        if (canPause) {
            if (paused) action(Rec.RESUME,"action_restart_timer",if (ru) "Продолжить" else "Resume","▶")
            else action(Rec.PAUSE,"action_pause_timer",if (ru) "Пауза" else "Pause","Ⅱ")
        }
        action(Rec.STOP,"action_close",if (ru) "Остановить и сохранить" else "Stop and save","×")
        return root
    }
}
