package com.hyperliquid.module

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class NativeSpringFactorsTest {
    @Test fun folmeDecayMatchesPhysicalSpringAtDifferentMasses() {
        for (mass in listOf(.2, .8, 1.0, 1.4, 3.0)) for (damping in listOf(.2, .4, .72)) {
            val config = Config(true, 50.0, damping, mass)
            val factors = CollapseGeometry.springFactors(config)
            // SpringOperator.getParameters and updateValues from the supplied Xiaomi plugin.
            val omega = 2 * PI / factors[1]
            val decay = omega * factors[0] * factors[2]
            val frequency = omega * sqrt(1 - factors[0].toDouble().pow(2))
            for (time in listOf(.1, .3, .7, 1.5)) {
                val reference = Spring().apply {
                    stiffness = config.stiffness; this.mass = mass; this.damping = damping
                    target = 1.0; step(time)
                }
                val nativePosition = 1 - exp(-decay * time) *
                    (cos(frequency * time) + decay / frequency * sin(frequency * time))
                assertEquals("mass=$mass damping=$damping time=$time", reference.x, nativePosition, 1e-6)
            }
        }
    }

    @Test fun presetTrajectoriesDifferFromStockChangeAndEachOther() {
        val curves = Presets.configurations.filterKeys { it != "Stock" }.toMutableMap()
        // Xiaomi CHANGE_EASE: damping .82, response .4 at islandAnimScale=1.
        curves["Xiaomi CHANGE_EASE"] = Config(true, (2 * PI / .4).pow(2), .82, 1.0)
        val entries = curves.entries.toList()
        for (i in entries.indices) for (j in i + 1 until entries.size) {
            fun curve(c: Config) = Spring().apply {
                stiffness = c.stiffness; damping = c.damping; mass = c.mass; target = 1.0
            }
            val a = curve(entries[i].value); val b = curve(entries[j].value)
            var difference = 0.0
            repeat(180) {
                a.step(1.0 / 120); b.step(1.0 / 120)
                difference = max(difference, abs(a.x - b.x))
            }
            assertTrue("${entries[i].key} / ${entries[j].key}: $difference", difference > .1)
        }
    }
}
