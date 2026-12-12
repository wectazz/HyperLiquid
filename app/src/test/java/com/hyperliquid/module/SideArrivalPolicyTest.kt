package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class SideArrivalPolicyTest {
    @Test fun selectedSecondaryBecomesPrimaryButFreshFullscreenArrivalDoesNot() {
        assertTrue(SideArrivalPolicy.secondaryTarget(106,106))
        assertFalse(SideArrivalPolicy.secondaryTarget(445,106))
        assertFalse(SideArrivalPolicy.secondaryTarget(0,0))
        assertTrue(SideArrivalPolicy.promoteToPrimary("Expanded",false))
        assertTrue(SideArrivalPolicy.promoteToPrimary("AppExpanded",true))
        assertFalse(SideArrivalPolicy.promoteToPrimary("AppExpanded",false))
        assertFalse(SideArrivalPolicy.promoteToPrimary("Deleted",true))
    }
    @Test fun returningClockCannotReplacePinnedMusic() {
        assertTrue(SideArrivalPolicy.routeToSmall("BigIsland","AppExpanded",true,false))
        assertTrue(SideArrivalPolicy.routeToSmall("SmallIsland","AppExpanded",true,false))
    }
    @Test fun openingAnAppOrCardDoesNotForceItIntoASmallCapsule() {
        assertFalse(SideArrivalPolicy.routeToSmall("BigIsland","AppExpanded",false,false))
        assertFalse(SideArrivalPolicy.routeToSmall("BigIsland","Expanded",true,false))
    }
    @Test fun manualSwapsAndDeletedActivitiesKeepNativeBehavior() {
        assertFalse(SideArrivalPolicy.routeToSmall("BigIsland","SmallIsland",true,true))
        assertFalse(SideArrivalPolicy.routeToSmall("BigIsland","Deleted",true,false))
        assertFalse(SideArrivalPolicy.routeToSmall(null,"Hidden",true,false))
    }
    @Test fun freshActivitiesUseTheSideSlotWhenPrimaryIsOccupied() {
        for(state in listOf("Init","Hidden","BigIsland","SmallIsland"))
            assertTrue(SideArrivalPolicy.routeToSmall("BigIsland",state,false,false))
    }
}
