package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class SecondarySwipePolicyTest {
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
    @Test fun primaryLeftWithoutHiddenActivityOnlyGivesFeedback() {
        assertTrue(SecondarySwipePolicy.idlePrimaryLeft("SwipeLeft",true,false))
        assertFalse(SecondarySwipePolicy.idlePrimaryLeft("SwipeLeft",true,true))
        assertFalse(SecondarySwipePolicy.idlePrimaryLeft("SwipeLeft",false,false))
        assertFalse(SecondarySwipePolicy.idlePrimaryLeft("SwipeRight",true,false))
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
