package com.hyperliquid.module

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class NativeSpringFactorsTest {
    @Test fun liquidNeckSurvivesUntilFastAndSlowCapsulesActuallySeparate() {
        for (duration in listOf(.15,.42,.8,1.2)) for(hz in listOf(60,120)) {
            val spring=SpringParameters.durationBounce(duration,.32)
            val settings=Config(enabled=true,stiffness=spring.stiffness,damping=spring.dampingRatio,mass=spring.mass)
            val response=CollapseGeometry.liquidTransitionResponse(settings)
            assertEquals(.65f*(duration/.42).toFloat(),response,.0001f)
            val gap=Spring(-.40).apply {configure(spring);retarget(.16)}
            val pair=LiquidPair().apply {begin(0.0,true)}
            val a=LiquidSdf.Shape(200f,70f,300f,100f)
            var visible=0
            repeat((duration*hz*6).toInt()+1) {i ->
                if(i>0) gap.step(1.0/hz)
                val b=LiquidSdf.Shape(400f+gap.x.toFloat()*100,70f,100f,100f)
                val f=pair.sample(i.toDouble()/hz,a,b,settings.liquid,response)
                if(gap.x>.01 && f.smoothing>0f && f.thickness>5f) visible++
            }
            assertTrue("bridge must remain visible after native separation: duration=$duration Hz=$hz frames=$visible",visible>=2)
        }
    }

    @Test fun compactSwipeUsesMainDurationAndBounceWithLiquidEnabled() {
        for ((property,scale) in listOf("CONTAINER_X" to 1f,"CONTAINER_CLIP_START_PROGRESS" to 1.08f,
            "CONTAINER_CLIP_TOP_PROGRESS" to .90f,"BIG_ISLAND_AREA_LEFT_TRANS_X" to 1.2f)) {
            val factors=listOf(.15,.42,1.2).map { duration ->
                val spring=SpringParameters.durationBounce(duration,.4)
                val settings=Config(enabled=true,stiffness=spring.stiffness,damping=spring.dampingRatio,
                    mass=spring.mass,liquid=LiquidSettings(duration=.77f,bounce=.1f,contentInertia=.2f))
                CollapseGeometry.compactSpringFactors(settings,property).also {
                    assertEquals(.6f,it[0],.0001f)
                    assertEquals(duration.toFloat()*scale,it[1],.0001f)
                    assertEquals(1f,it[2],0f)
                }
            }
            assertEquals(8f,factors.last()[1]/factors.first()[1],.0001f)
        }
    }

    @Test fun smallMusicReturnDoesNotInheritTheExpandedCardsOvershootDistance() {
        val c = Presets.configurations.getValue("Как на видео")
        for ((width, height) in listOf(1131f to 540f, 600f to 280f, 150f to 120f)) {
            val target = 106f
            val damping = CollapseGeometry.smallReturnDamping(c.damping, width, height, target, target)
            for (size in listOf(width, height)) for (velocityFraction in listOf(-.5, 0.0, .5)) {
                val spring = Spring(size.toDouble(), velocityFraction * sqrt(c.stiffness / c.mass) * (size - target)).apply {
                    stiffness = c.stiffness; mass = c.mass; this.damping = damping; retarget(target.toDouble())
                }
                var minimum = size.toDouble()
                repeat(240) { spring.step(1.0 / 120); minimum = min(minimum, spring.x) }
                assertTrue("$width x $height velocity=$velocityFraction minimum=$minimum", minimum >= target * .88)
                if (size == width && width >= 600 && velocityFraction == 0.0) assertTrue(minimum <= target * .95)
                assertEquals(target.toDouble(), spring.x, .01)
            }
        }
        assertEquals(c.damping, CollapseGeometry.smallReturnDamping(c.damping, 100f, 100f, 200f, 200f), 0.0)
        assertEquals(1.2, CollapseGeometry.smallReturnDamping(1.2, 1100f, 500f, 100f, 100f), 0.0)
    }

    @Test fun pressedContourAndContentGrowTogetherAroundTheSameCenter() {
        for (amount in listOf(.02f, .04f, .08f)) {
            val bounds = CollapseGeometry.pressedBounds(40f, 9f, 440f, 109f, amount)!!
            assertEquals(480f, bounds[0] + bounds[2], .001f)
            assertEquals(118f, bounds[1] + bounds[3], .001f)
            assertEquals(400f * (1f + amount), bounds[2] - bounds[0], .001f)
            assertEquals(100f * (1f + amount), bounds[3] - bounds[1], .001f)
            val fit = CollapseGeometry.fitContent(400f, 100f, 40f, 9f, 200f, 50f,
                bounds[0], bounds[1], bounds[2], bounds[3])!!
            assertEquals(1f + amount, fit[0], .0001f)
            assertEquals(1f + amount, fit[1], .0001f)
            assertEquals(0f, fit[2], .001f)
            assertEquals(0f, fit[3], .001f)
        }
        assertNull(CollapseGeometry.pressedBounds(1f, 0f, 0f, 10f, .1f))
        assertNull(CollapseGeometry.pressedBounds(0f, 0f, 10f, 10f, 1f))
        assertNull(CollapseGeometry.pressedBounds(0f, 0f, Float.NaN, 10f, .1f))
    }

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

    @Test fun videoProfileHasOneSmallReboundAndSettles() {
        val c = Presets.configurations.getValue("Как на видео")
        val spring = Spring().apply {
            stiffness = c.stiffness; damping = c.damping; mass = c.mass; target = 1.0
        }
        var maximum = 0.0
        repeat(120) { spring.step(1.0 / 120); maximum = max(maximum, spring.x) }
        assertTrue(maximum in 1.03..1.08)
        assertEquals(1.0, spring.x, .002)
    }

    @Test fun interruptedPressKeepsMotionAndReturnsWithoutAJump() {
        val c = Presets.configurations.getValue("Как на видео")
        for (held in listOf(.03, .08, .2, 1.0)) {
            val spring = Spring(1.0).apply {
                stiffness = c.stiffness; damping = c.damping; mass = c.mass
                retarget(1.04); step(held)
            }
            val position = spring.x; val velocity = spring.velocity
            spring.retarget(1.0)
            assertEquals(position, spring.x, 0.0)
            assertEquals(velocity, spring.velocity, 0.0)
            repeat(240) {
                spring.step(1.0 / 120)
                assertTrue(spring.x in .99..1.05)
            }
            assertEquals(1.0, spring.x, .0001)
        }
    }
}
