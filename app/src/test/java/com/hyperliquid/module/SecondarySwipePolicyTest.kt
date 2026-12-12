package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class SecondarySwipePolicyTest {
    @Test fun hiddenCircleEndsInsideThePrimaryBeforeItDisappears() {
        val center=SecondarySwipePolicy.mergeCenter(361f,806f,106f)
        assertTrue(center-106f*.3f>361f)
        assertTrue(center+106f*.3f<806f)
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
