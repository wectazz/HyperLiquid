package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class RecordingTimelineTest {
    @Test fun dropsBothTracksAndWaitsForVideoSync() {
        val t = RecordingTimeline(1)
        assertEquals(100000L,t.timestamp(1,100000,true,100))
        t.pause(101)
        assertNull(t.timestamp(0,200000,true,200))
        assertNull(t.timestamp(1,200000,true,200))
        t.resume()
        assertNull(t.timestamp(0,900000,true,900))
        assertNull(t.timestamp(1,950000,false,950))
        assertEquals(116667L,t.timestamp(1,1000000,true,1000))
        assertNull(t.timestamp(0,980000,false,1002))
        assertEquals(126667L,t.timestamp(0,1010000,false,1010))
        assertEquals(899L,t.excludedMs)
        assertEquals(0L,t.pausedAt)
    }

    @Test fun repeatedCutsPreserveContinuousOutput() {
        val t = RecordingTimeline(0)
        t.timestamp(0,0,true,1)
        repeat(3) { n ->
            t.pause(10L + n*1000)
            t.resume()
            val pts = (n+1)*1000000L
            assertEquals((n+1)*16667L,t.timestamp(0,pts,true,1000L+n*1000))
        }
    }
}
