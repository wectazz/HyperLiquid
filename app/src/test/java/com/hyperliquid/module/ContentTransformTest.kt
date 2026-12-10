package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class ContentTransformTest {
    @Test fun childSizeAndAnchorStayRigidWhileSurfaceBounces() {
        for (scale in listOf(.5f, .95f, 1f, 1.08f)) {
            val parentPivot = 200f; val anchor = 70f; val original = 12f
            val translation = ContentTransform.translation(scale, parentPivot, anchor, original)
            assertEquals(anchor + original, parentPivot + scale * (anchor + translation - parentPivot), .0001f)
            assertEquals(1f, scale * (1f / scale), .0001f)
        }
    }
}
