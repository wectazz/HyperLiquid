package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class CollapseGeometryTest {
    @Test fun contourImpactIsBoundedAsymmetricAndDoesNotInventMotionAtRest() {
        assertArrayEquals(FloatArray(4), CollapseGeometry.impactVelocities(0.0, 0.0, 60f, .4f), 0f)
        val v = CollapseGeometry.impactVelocities(200.0, -1000.0, 60f, .4f)
        assertTrue(v[0] < 0 && v[1] > 0 && v[2] > 0 && v[3] < 0)
        assertTrue(kotlin.math.abs(v[0]) != kotlin.math.abs(v[1]))
        assertTrue(v.all { kotlin.math.abs(it) <= 60f })
    }
    @Test fun shrinkingContentKeepsItsAspectRatioAndRemainsVisibleMidway() {
        val scale = CollapseGeometry.contentScale(360f, 200f, 120f, 36f, .5f)
        assertEquals(360f / 200f, (360f * scale) / (200f * scale), .00001f)
        assertTrue(scale < 1f && scale > 0f)
        assertTrue(CollapseGeometry.contentAlpha(.5f) > .5f)
    }
    @Test fun nativeSpringFactorsRecoverConfiguredStiffness() {
        for(c in Presets.configurations.values) {
            val response = CollapseGeometry.springResponse(c.stiffness, c.mass).toDouble()
            val omega = 2 * kotlin.math.PI / response
            assertEquals(c.stiffness, omega * omega * c.mass, .001)
        }
    }
    @Test fun startsExpandedAndEndsAtIsland() {
        assertEquals(0f, CollapseGeometry.progress(0f, 200f), 0f)
        val p = CollapseGeometry.progress(-160f, 200f)
        assertEquals(1f, p, 0f)
        assertEquals(120f, CollapseGeometry.mix(360f, 120f, p), 0f)
        assertEquals(36f, CollapseGeometry.mix(200f, 36f, p), 0f)
        assertEquals(0f, CollapseGeometry.contentAlpha(p), 0f)
    }

    @Test fun widthAndHeightNarrowTogetherAndStayBounded() {
        var previousWidth = 360f
        var previousHeight = 200f
        for (i in 0..1000) {
            val p = CollapseGeometry.progress(-i.toFloat(), 200f)
            val width = CollapseGeometry.mix(360f, 120f, p)
            val height = CollapseGeometry.mix(200f, 36f, p)
            assertTrue(width in 120f..360f && height in 36f..200f)
            assertTrue(width <= previousWidth && height <= previousHeight)
            assertTrue(CollapseGeometry.contentAlpha(p) in 0f..1f)
            assertTrue(CollapseGeometry.contentBlur(p) in 0f..0.6f)
            previousWidth = width; previousHeight = height
        }
        val p = CollapseGeometry.progress(-40f, 200f)
        assertTrue(CollapseGeometry.mix(360f, 120f, p) < 360f)
        assertTrue(CollapseGeometry.mix(200f, 36f, p) < 200f)
    }

    @Test fun cancelledDragReturnsToExactExpandedGeometry() {
        val p = CollapseGeometry.progress(0f, 200f)
        assertEquals(360f, CollapseGeometry.mix(360f, 120f, p), 0f)
        assertEquals(1f, CollapseGeometry.contentAlpha(p), 0f)
        assertEquals(0f, CollapseGeometry.contentBlur(p), 0f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidDimensions() { CollapseGeometry.progress(-10f, 0f) }
}
