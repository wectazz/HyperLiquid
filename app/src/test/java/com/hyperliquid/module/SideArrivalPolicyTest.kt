package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class SideArrivalPolicyTest {
    @Test fun fullscreenReturnNeverPromotesTheIncomingActivity() {
        assertTrue(SideArrivalPolicy.promoteToPrimary("Expanded"))
        for(kind in listOf("AppExpanded","BigIsland","SmallIsland","Hidden","Deleted"))
            assertFalse(SideArrivalPolicy.promoteToPrimary(kind))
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
