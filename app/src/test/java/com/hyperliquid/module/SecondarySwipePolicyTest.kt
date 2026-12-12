package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class SecondarySwipePolicyTest {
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
