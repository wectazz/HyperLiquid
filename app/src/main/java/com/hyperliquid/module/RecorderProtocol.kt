package com.hyperliquid.module

internal object RecorderProtocol {
    const val PACKAGE = "com.miui.screenrecorder"
    const val HOST = "com.android.systemui"
    const val ACTION = "com.hyperliquid.module.RECORDER_PANEL"
    const val ACK = 1
    const val STOP = 3
    const val RESTORE = 7
    const val PAUSE = 8
    const val RESUME = 9

    fun button(command: Int, recording: Boolean): String? = when (command) {
        STOP -> if (recording) "screen_record_switch" else null
        else -> null
    }

    fun elapsed(base: Long, now: Long): String {
        val t = (now - base).coerceAtLeast(0) / 1000
        fun Long.two() = toString().padStart(2, '0')
        return (if (t >= 3600) "${t / 3600}:" else "") + (t / 60 % 60).two() + ":" + (t % 60).two()
    }
}
