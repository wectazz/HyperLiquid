package com.hyperliquid.module

/** Counters contain no notification data. Emits on events only, with bounded log frequency. */
class AnimationTrace(private val now: () -> Long = System::nanoTime) {
    enum class Event { DISPATCH, UP, TARGET_SENT, BYPASS, ERROR }
    private val counts = IntArray(Event.entries.size)
    private var lastReport: Long? = null
    var parameters: String = ""

    fun record(event: Event, reason: String): String? {
        counts[event.ordinal]++
        val time = now()
        val firstImportant = counts[event.ordinal] == 1 && (event == Event.TARGET_SENT || event == Event.ERROR)
        if (!firstImportant && lastReport?.let { time - it < 2_000_000_000L } == true) return null
        lastReport = time
        return "dispatch=${counts[0]} up=${counts[1]} targetsSent=${counts[2]} bypass=${counts[3]} errors=${counts[4]}\n" +
            "$parameters\n${reason.take(400)}"
    }
}
