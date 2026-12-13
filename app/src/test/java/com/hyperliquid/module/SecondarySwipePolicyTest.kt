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
    @Test fun primaryRightRestoresWhenAnotherActivityIsHidden() {
        assertEquals(SecondarySwipePolicy.Action.RESTORE,SecondarySwipePolicy.action("SwipeRight",true,false,true,false,true))
        assertEquals(SecondarySwipePolicy.Action.STRETCH,SecondarySwipePolicy.action("SwipeRight",true,false,true,true,true))
        assertEquals(SecondarySwipePolicy.Action.STRETCH,SecondarySwipePolicy.action("SwipeRight",true,false,true,true,false))
        assertEquals(SecondarySwipePolicy.Action.HIDE_SECONDARY,SecondarySwipePolicy.action("SwipeLeft",false,true,true,true,false))
    }
    @Test fun leftCanHideTheRemainingPrimaryAfterSecondaryIsHidden() {
        assertEquals(SecondarySwipePolicy.Action.HIDE_PRIMARY,SecondarySwipePolicy.action("SwipeLeft",true,false,true,false,true))
        assertEquals(SecondarySwipePolicy.Action.RESTORE,SecondarySwipePolicy.action("SwipeRight",false,true,true,true,true))
        assertEquals(SecondarySwipePolicy.Action.STRETCH,SecondarySwipePolicy.action("SwipeLeft",true,false,true,true,true))
    }
    @Test fun singleActivityHidesInEitherDirection() {
        for(event in listOf("SwipeLeft","SwipeRight"))
            assertEquals(SecondarySwipePolicy.Action.HIDE_PRIMARY,SecondarySwipePolicy.action(event,true,false,true,false,false))
    }
    @Test fun cutoutVisibilityFollowsRemainingGeometryAndDoesNotRebound() {
        for(samples in listOf(8,120)) {
            val fade=SecondarySwipePolicy.CutoutFade(580f,32f,640f,92f,18f)
            repeat(samples) { i ->
                val outside=200f-180f*i/samples
                assertEquals(1f,fade.sample(580f-outside,9f,640f+outside,115f),0f)
            }
            assertEquals(.5f,fade.sample(580f,32f,649.5f,92f),.001f)
            assertEquals(0f,fade.sample(580f,32f,640f,92f),0f)
            assertEquals(0f,fade.sample(570f,32f,650f,92f),0f)
        }
    }
    @Test fun unavailableGesturesStretchWithoutSlotChanges() {
        assertEquals(SecondarySwipePolicy.Action.STRETCH,SecondarySwipePolicy.action("SwipeLeft",true,false,true,true,false))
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
    @Test fun underlapRunsOnlyWhereTheNativeCapsuleBoundsIntersect() {
        val main=BridgeGeometry.Bounds(414f,9f,806f,115f)
        assertTrue(BridgeGeometry.overlaps(main,BridgeGeometry.Bounds(700f,9f,806f,115f)))
        assertTrue(BridgeGeometry.overlaps(main,BridgeGeometry.Bounds(780f,9f,886f,115f)))
        assertFalse(BridgeGeometry.overlaps(main,BridgeGeometry.Bounds(806f,9f,912f,115f)))
        assertFalse(BridgeGeometry.overlaps(main,BridgeGeometry.Bounds(824f,9f,930f,115f)))
        assertFalse(BridgeGeometry.overlaps(main,BridgeGeometry.Bounds(780f,115f,886f,221f)))
    }
    @Test fun nativeHiddenTransitionsCanStartABridge() {
        assertTrue(BridgeGeometry.isCommittedTransition("SmallIsland","Hidden"))
        assertTrue(BridgeGeometry.isCommittedTransition("Hidden","SmallIsland"))
        assertFalse(BridgeGeometry.isCommittedTransition("BigIsland","Hidden"))
        assertFalse(BridgeGeometry.isCommittedTransition("Expanded","Hidden"))
    }
}
