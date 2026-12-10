package com.hyperliquid.module

import com.hyperliquid.module.BridgeGeometry.Bounds
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class BridgeGeometryTest {
    @Test fun onlyCommittedCompactChangesStartConnections() {
        for ((from,to) in listOf("BigIsland" to "SmallIsland", "SmallIsland" to "BigIsland", "Init" to "SmallIsland", "BigIsland" to "Deleted"))
            assertTrue(BridgeGeometry.isCommittedTransition(from,to))
        for ((from,to) in listOf("BigIsland" to "BigIsland", "SmallIsland" to "Expanded", "Expanded" to "BigIsland", "Hidden" to "SmallIsland", "BigIsland" to "Hidden"))
            assertFalse(BridgeGeometry.isCommittedTransition(from,to))
    }

}
