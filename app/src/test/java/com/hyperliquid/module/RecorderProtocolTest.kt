package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test
import com.hyperliquid.module.RecorderProtocol as Rec

class RecorderProtocolTest {
    @Test fun staleToggleCannotReverseTheRequestedAction() {
        assertNull(Rec.button(Rec.STOP,false))
        assertEquals("screen_record_switch",Rec.button(Rec.STOP,true))
    }
    @Test fun busyPanelOnlyOffersStop() {
        for (command in listOf(Rec.PAUSE,Rec.RESUME,Rec.ACK,Rec.RESTORE)) {
            assertNull(Rec.button(command,true))
            assertNull(Rec.button(command,false))
        }
        assertNull(Rec.button(234,false))
    }
    @Test fun elapsedUsesRecorderClockAndHandlesLongSessions() {
        assertEquals("00:00",Rec.elapsed(1000,900))
        assertEquals("01:05",Rec.elapsed(1000,66999))
        assertEquals("1:00:02",Rec.elapsed(2000,3604000))
    }
}
