package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class CollapseGeometryTest {
    @Test fun contentAndContourShareAllFourCornersThroughoutCollapse() {
        for (i in 0..100) {
            val p = i / 100f
            val left = CollapseGeometry.mix(44f, 361f, p); val right = CollapseGeometry.mix(1175f, 806f, p)
            val top = 9f; val bottom = CollapseGeometry.mix(270f, 115f, p)
            val fit = CollapseGeometry.fitContent(1131f, 261f, 44f, 9f, 565.5f, 130.5f, left, top, right, bottom)!!
            val actualLeft = 44f + 565.5f + fit[2] - 565.5f * fit[0]
            val actualTop = 9f + 130.5f + fit[3] - 130.5f * fit[1]
            assertEquals(left, actualLeft, .001f); assertEquals(top, actualTop, .001f)
            assertEquals(right, actualLeft + 1131f * fit[0], .001f)
            assertEquals(bottom, actualTop + 261f * fit[1], .001f)
        }
    }
    @Test fun contentFitRejectsUnavailableLayout() {
        assertNull(CollapseGeometry.fitContent(0f, 261f, 44f, 9f, 0f, 0f, 44f, 9f, 100f, 100f))
    }
    @Test fun backgroundUsesTheSameTranslatedRectangleAsNativeOutline() {
        assertArrayEquals(intArrayOf(380, 19, 825, 125),
            CollapseGeometry.backgroundBounds(19f, 10f, 361f, 9f, 806f, 115f))
        assertArrayEquals(intArrayOf(361, 9, 806, 115),
            CollapseGeometry.backgroundBounds(0f, 0f, 361f, 9f, 806f, 115f))
    }
    @Test fun invalidBackgroundGeometryIsLeftToXiaomi() {
        assertNull(CollapseGeometry.backgroundBounds(Float.NaN, 0f, 0f, 0f, 10f, 10f))
        assertNull(CollapseGeometry.backgroundBounds(0f, 0f, 10f, 0f, 0f, 10f))
        assertNull(CollapseGeometry.backgroundBounds(0f, 0f, 0f, 0f, .1f, .1f))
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

    @Test fun heldSwipeKeepsTheCardCenteredEvenBeyondTheCollapseThreshold() {
        var lastWidth=1120f
        for(distance in listOf(0f,-30f,-120f,-220f,-1000f)) {
            val p=CollapseGeometry.progress(distance,240f)
            val (l,t,r,b)=CollapseGeometry.heldBounds(50f,132f,1170f,372f,392f,106f,p)
            assertEquals(610f,(l+r)/2,.001f)
            assertEquals(252f,(t+b)/2,.001f)
            assertTrue(t>=132f && b<=372f)
            assertTrue(r-l in 784f..lastWidth && b-t>=168f)
            lastWidth=r-l
        }
        assertTrue(lastWidth<1120f)
    }
}
