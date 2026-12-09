package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class AnimationTraceTest {
    @Test fun countsSuppressedEventsAndPublishesFirstSuccess() {
        var time = 0L
        val trace = AnimationTrace { time }
        assertNotNull(trace.record(AnimationTrace.Event.DISPATCH, "dispatch"))
        repeat(100) { assertNull(trace.record(AnimationTrace.Event.UP, "up")) }
        assertTrue(trace.record(AnimationTrace.Event.TARGET_SENT, "sent")!!.contains("up=100 targetsSent=1"))
        time = 2_000_000_001
        assertTrue(trace.record(AnimationTrace.Event.BYPASS, "geometry rejected")!!.contains("geometry rejected"))
    }

    @Test fun firstErrorIsReportedDespiteRateLimit() {
        val trace = AnimationTrace { 0L }
        trace.record(AnimationTrace.Event.DISPATCH, "dispatch")
        assertTrue(trace.record(AnimationTrace.Event.ERROR, "failed")!!.contains("errors=1"))
        assertNull(trace.record(AnimationTrace.Event.ERROR, "failed again"))
    }
}
