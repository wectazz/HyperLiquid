package com.hyperliquid.module

import org.junit.Assert.assertEquals
import org.junit.Test

class ReferencePresetTest {
    @Test fun referenceMatchesSavedMotion() {
        val c = Presets.configurations.getValue("Как на видео")
        assertEquals(.6024663f, CollapseGeometry.springResponse(c.stiffness, c.mass), 0f)
        assertEquals(.35426676f, (1 - c.damping).toFloat(), 0f)
        assertEquals(.12f, c.pressExpansion, 0f)
        assertEquals(.7026882f, c.firstArrivalSpeed, 0f)
        assertEquals(2f, c.sideArrivalAdvance, 0f)
        assertEquals(.9974132f, c.liquid.thickness, 0f)
        assertEquals(.9508595f, c.liquid.viscosity, 0f)
    }

    @Test fun everyLiquidSliderRoundTripsForBothFixedProfiles() {
        for (c in Presets.configurations.values) {
            val saved = c.liquid.preferenceValues()
            assertEquals(LiquidSettings.knobs.map { "liquid_" + it.key }.toSet(), saved.keys)
            assertEquals(c.liquid, LiquidSettings.read({ key, _ -> saved.getValue(key) }, { _, default -> default }))
        }
    }
}
