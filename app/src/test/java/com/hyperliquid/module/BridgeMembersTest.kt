package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class BridgeMembersTest {
    @Test fun hidingOneOfThreeActivitiesKeepsTheRetiringSecondary() {
        val before=mapOf(10 to "BigIsland",20 to "SmallIsland")
        val after=mapOf(10 to "BigIsland")
        val scene=BridgeMembers.select(before,after,setOf(20))!!
        // A third Hidden native root may still have a visible background during retirement.
        assertEquals(listOf(10,20),listOf(30,20,10).filter {it in scene}.sorted())
    }

    @Test fun replacingSecondaryConnectsOutgoingActivityBeforeTheQueuedArrival() {
        val before=mapOf(10 to "BigIsland",20 to "SmallIsland")
        val after=mapOf(10 to "BigIsland",30 to "SmallIsland")
        assertEquals(BridgeMembers(10,20),BridgeMembers.select(before,after,setOf(20)))
        assertEquals(BridgeMembers(10,30),BridgeMembers.select(before,after,emptySet()))
    }

    @Test fun twoActivitiesOfTheSameAppStillHaveDifferentContentIdentities() {
        // Timer and stopwatch share a package; the pair is selected by native identity.
        assertEquals(BridgeMembers(11,12),BridgeMembers.select(
            mapOf(11 to "BigIsland",12 to "SmallIsland"),mapOf(11 to "BigIsland"),setOf(12)))
        assertNull(BridgeMembers.select(mapOf(11 to "BigIsland"),emptyMap(),emptySet()))
        assertNull(BridgeMembers.select(emptyMap(),mapOf(11 to "BigIsland"),emptySet()))
    }
}
