package com.hyperliquid.module
import org.junit.Assert.*
import org.junit.Test
class SpringTest {
 @Test fun frameRateIndependence() {
  for(d in listOf(.2,.72,1.0,2.0)) {
   val results=listOf(60,90,120,144).map {hz->Spring().apply {target=100.0;damping=d;repeat(hz*2){step(1.0/hz)}}}
   for(s in results){assertEquals(results[0].x,s.x,1e-8);assertEquals(results[0].velocity,s.velocity,1e-8)}
  }
 }
 @Test fun retargetPreservesVelocity() {val s=Spring();s.target=100.0;s.step(.1);val v=s.velocity;s.target=-10.0;assertEquals(v,s.velocity,0.0);repeat(10000){s.target=if(it%2==0)10.0 else -10.0;s.step(.007);assertTrue(s.x.isFinite()&&s.velocity.isFinite())}}
 @Test fun settlesAndBoundsRubber() {for(d in listOf(.2,1.0,2.0)){val s=Spring();s.damping=d;s.target=10.0;repeat(144*30){s.step(1.0/144)};assertTrue(s.resting())};assertTrue(rubber(1e9,30.0)<30);assertEquals(-rubber(50.0,30.0),rubber(-50.0,30.0),0.0)}
 @Test(expected=IllegalArgumentException::class) fun rejectsInvalidPhysics(){Spring().apply {mass=0.0;step(.1)}}
 @Test fun allPresetsSettle() {for(c in Presets.configurations.values) {val s=Spring();s.stiffness=c.stiffness;s.damping=c.damping;s.mass=c.mass;s.target=120.0;repeat(144*15){s.step(1.0/144)};assertTrue(s.resting())}}
}
