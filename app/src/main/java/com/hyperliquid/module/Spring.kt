package com.hyperliquid.module
import kotlin.math.*

/** Exact damped oscillator solution. Retargeting never resets velocity. */
class Spring(var x: Double = 0.0, var velocity: Double = 0.0) {
 var target = x
 var stiffness = 250.0
 var damping = 0.72
 var mass = 1.0
 fun configure(parameters: SpringParameters) {
  mass = parameters.mass; stiffness = parameters.stiffness; damping = parameters.dampingRatio
 }
 fun retarget(value: Double) { require(value.isFinite()); target = value }
 fun impulse(momentum: Double) { require(momentum.isFinite()); velocity += momentum / mass }
 fun step(dt: Double) {
  require(dt.isFinite() && dt >= 0 && stiffness.isFinite() && stiffness > 0 && mass.isFinite() && mass > 0 && damping.isFinite() && damping >= 0)
  val w = sqrt(stiffness/mass); val a = damping*w; val y = x-target; val v = velocity
  if (abs(damping-1.0)<1e-6) {
   val b=v+w*y; val e=exp(-w*dt)
   x=target+(y+b*dt)*e; velocity=(v-w*b*dt)*e
  } else if (damping < 1.0) {
   val b=sqrt(w*w-a*a); val e=exp(-a*dt); val c=cos(b*dt); val s=sin(b*dt)
   x=target+e*(y*c+(v+a*y)*s/b)
   velocity=e*(v*c-(a*v+w*w*y)*s/b)
  } else {
   val q=sqrt(a*a-w*w); val r1=-w*w/(a+q); val r2=-a-q
   val c1=(v-r2*y)/(r1-r2); val c2=y-c1
   x=target+c1*exp(r1*dt)+c2*exp(r2*dt)
   velocity=r1*c1*exp(r1*dt)+r2*c2*exp(r2*dt)
  }
 }
 fun resting() = abs(x-target)<0.05 && abs(velocity)<0.05
}
fun rubber(distance: Double, limit: Double): Double = limit*distance/(limit+abs(distance))
