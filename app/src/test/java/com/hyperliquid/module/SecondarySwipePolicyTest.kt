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
    @Test fun primaryRightRestoresAndNeverHidesThePrimary() {
        assertEquals(SecondarySwipePolicy.Action.RESTORE,SecondarySwipePolicy.action("SwipeRight",true,false,true,false,true))
        assertEquals(SecondarySwipePolicy.Action.STRETCH,SecondarySwipePolicy.action("SwipeRight",true,false,true,true,true))
        for(small in listOf(false,true))
            assertEquals(SecondarySwipePolicy.Action.STRETCH,SecondarySwipePolicy.action("SwipeRight",true,false,true,small,false))
        assertEquals(SecondarySwipePolicy.Action.HIDE_SECONDARY,SecondarySwipePolicy.action("SwipeLeft",false,true,true,true,false))
    }
    @Test fun outwardSwipesRestoreWithoutReplacingAnOccupiedPrimary() {
        assertEquals(SecondarySwipePolicy.Action.RESTORE,SecondarySwipePolicy.action("SwipeLeft",true,false,true,false,true))
        assertEquals(SecondarySwipePolicy.Action.RESTORE,SecondarySwipePolicy.action("SwipeRight",false,true,true,true,true))
        assertEquals(SecondarySwipePolicy.Action.STRETCH,SecondarySwipePolicy.action("SwipeLeft",true,false,true,true,true))
    }
    @Test fun nothingHiddenMeansStretchWithoutSlotChanges() {
        for(small in listOf(false,true))
            assertEquals(SecondarySwipePolicy.Action.STRETCH,SecondarySwipePolicy.action("SwipeLeft",true,false,true,small,false))
        assertEquals(SecondarySwipePolicy.Action.STRETCH,SecondarySwipePolicy.action("SwipeRight",false,true,true,true,false))
        assertEquals(SecondarySwipePolicy.Action.NATIVE,SecondarySwipePolicy.action("Other",true,false,true,true,false))
        assertEquals(SecondarySwipePolicy.Action.NATIVE,SecondarySwipePolicy.action("SwipeLeft",false,false,true,true,true))
    }
    @Test fun cameraDefaultRestoresTheHiddenSecondaryInsteadOfDelegatingToNativeHide() {
        val main=SecondarySwipePolicy.primaryTarget(false,false,true)
        assertTrue(main)
        assertEquals(SecondarySwipePolicy.Action.RESTORE,SecondarySwipePolicy.action("SwipeRight",main,false,true,false,true))
        assertEquals(SecondarySwipePolicy.Action.STRETCH,SecondarySwipePolicy.action("SwipeLeft",main,false,true,true,false))
        assertFalse(SecondarySwipePolicy.primaryTarget(false,true,true))
        assertFalse(SecondarySwipePolicy.primaryTarget(true,true,true))
        assertFalse(SecondarySwipePolicy.primaryTarget(false,false,false))
        assertEquals(SecondarySwipePolicy.Action.HIDE_SECONDARY,SecondarySwipePolicy.action("SwipeLeft",false,true,true,true,false))
    }
    @Test fun nativeHiddenTransitionsCanStartABridge() {
        assertTrue(BridgeGeometry.isCommittedTransition("SmallIsland","Hidden"))
        assertTrue(BridgeGeometry.isCommittedTransition("Hidden","SmallIsland"))
        assertFalse(BridgeGeometry.isCommittedTransition("BigIsland","Hidden"))
        assertFalse(BridgeGeometry.isCommittedTransition("Expanded","Hidden"))
    }
}
