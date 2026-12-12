package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class SecondarySwipePolicyTest {
    @Test fun contentAppearsOnlyAsTheSecondaryEmergesAndFadesOnTheReversePath() {
        assertEquals(0f,SecondarySwipePolicy.visibleFraction(690f,796f,806f),0f)
        assertEquals(.5f,SecondarySwipePolicy.visibleFraction(753f,859f,806f),.0001f)
        assertEquals(1f,SecondarySwipePolicy.visibleFraction(824f,930f,806f),0f)
        assertEquals(0f,SecondarySwipePolicy.visibleFraction(806f,806f,806f),0f)
    }
    @Test fun absorptionRequiresTheWholeCircleAndClippingStopsAtThePrimaryEdge() {
        assertFalse(SecondarySwipePolicy.absorbed(780f,886f,361f,806f))
        assertTrue(SecondarySwipePolicy.absorbed(694f,800f,361f,806f))
        assertFalse(SecondarySwipePolicy.absorbed(300f,406f,361f,806f))
        assertEquals(607,SecondarySwipePolicy.clipStart(606.4f,0,1220))
        assertEquals(1220,SecondarySwipePolicy.clipStart(1500f,0,1220))
    }
    @Test fun hiddenCircleEndsInsideThePrimaryBeforeItDisappears() {
        val center=SecondarySwipePolicy.mergeCenter(361f,806f,106f)
        assertTrue(center-106f*.5f>361f)
        assertTrue(center+106f*.5f<806f)
    }
    @Test fun primaryLeftAlwaysOnlyGivesFeedback() {
        assertTrue(SecondarySwipePolicy.idlePrimaryLeft("SwipeLeft",true))
        assertFalse(SecondarySwipePolicy.idlePrimaryLeft("SwipeLeft",false))
        assertFalse(SecondarySwipePolicy.idlePrimaryLeft("SwipeRight",true))
    }
    @Test fun onlySecondaryLeftHides() {
        assertTrue(SecondarySwipePolicy.hide("SwipeLeft",true,true))
        assertFalse(SecondarySwipePolicy.hide("SwipeLeft",false,true))
        assertFalse(SecondarySwipePolicy.hide("SwipeRight",true,true))
        assertFalse(SecondarySwipePolicy.hide("SwipeLeft",true,false))
    }
    @Test fun primaryRightRestoresOnlyAnExistingHiddenActivityIntoAnEmptySlot() {
        assertTrue(SecondarySwipePolicy.restore("SwipeRight",true,true,true))
        assertFalse(SecondarySwipePolicy.restore("SwipeRight",false,true,true))
        assertFalse(SecondarySwipePolicy.restore("SwipeRight",true,false,true))
        assertFalse(SecondarySwipePolicy.restore("SwipeRight",true,true,false))
        assertFalse(SecondarySwipePolicy.restore("SwipeLeft",true,true,true))
    }
    @Test fun nativeHiddenTransitionsCanStartABridge() {
        assertTrue(BridgeGeometry.isCommittedTransition("SmallIsland","Hidden"))
        assertTrue(BridgeGeometry.isCommittedTransition("Hidden","SmallIsland"))
        assertFalse(BridgeGeometry.isCommittedTransition("BigIsland","Hidden"))
        assertFalse(BridgeGeometry.isCommittedTransition("Expanded","Hidden"))
    }
}
