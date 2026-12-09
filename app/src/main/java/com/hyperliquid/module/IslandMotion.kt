package com.hyperliquid.module
import android.view.*
import android.graphics.Canvas
/** Runs only while moving and removes its frame callback when the view detaches. */
class IslandMotion(private val view:View):Choreographer.FrameCallback,View.OnAttachStateChangeListener {
 var config=Config()
 val x=Spring();val y=Spring()
 private var last=0L;private var scheduled=false
 private var tracker:VelocityTracker?=null
 private var downX=0f;private var downY=0f
 private var dragging=false
 private val location=IntArray(2)
 val renderer=LiquidRenderer()
 private val left=Spring();private val top=Spring();private val right=Spring();private val bottom=Spring()
 private val bounds=arrayOf(left,top,right,bottom)
 private val values=FloatArray(4)
 private var seeded=false
 private val springs=arrayOf(x,y,left,top,right,bottom)
 fun draw(canvas:Canvas,l:Float,t:Float,r:Float,b:Float,alpha:Float) {
  values[0]=l;values[1]=t;values[2]=r;values[3]=b
  var moving=false
  for(i in bounds.indices) {
   val s=bounds[i];s.target=values[i].toDouble()
   if(!seeded)s.x=s.target
   if(!s.resting())moving=true
  }
  seeded=true
  renderer.draw(canvas,left.x.toFloat(),top.x.toFloat(),right.x.toFloat(),bottom.x.toFloat(),x.x.toFloat(),y.x.toFloat(),alpha,config)
  if(moving)wake()
 }
 init { view.addOnAttachStateChangeListener(this) }
 fun touch(e:MotionEvent) {
  if(!config.enabled)return
  if(e.actionMasked==MotionEvent.ACTION_DOWN) {
   view.getLocationOnScreen(location)
   dragging=seeded && e.rawX-location[0]>=left.x && e.rawX-location[0]<=right.x && e.rawY-location[1]>=top.x && e.rawY-location[1]<=bottom.x
  }
  if(!dragging)return
  val height=(bottom.x-top.x).coerceAtLeast(1.0)
  when(e.actionMasked) {
   MotionEvent.ACTION_DOWN->{ tracker?.recycle();tracker=VelocityTracker.obtain();downX=e.rawX;downY=e.rawY }
   MotionEvent.ACTION_MOVE->{x.target=rubber((e.rawX-downX).toDouble(),height*.35)*config.elasticity;y.target=rubber((e.rawY-downY).toDouble(),height*.2)*config.elasticity}
   MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{
    tracker?.addMovement(e);tracker?.computeCurrentVelocity(1000,4000f)
    if(e.actionMasked==MotionEvent.ACTION_UP) {x.velocity+=(tracker?.xVelocity?:0f)*config.velocity;y.velocity+=(tracker?.yVelocity?:0f)*config.velocity}
    x.target=0.0;y.target=0.0;tracker?.recycle();tracker=null;dragging=false
   }
  }
  tracker?.addMovement(e);wake()
 }
 fun wake() {if(!scheduled && view.isAttachedToWindow){scheduled=true;Choreographer.getInstance().postFrameCallback(this)}}
 override fun doFrame(time:Long) {
  scheduled=false
  if(!view.isShown || !config.enabled){last=0;return}
  if(last!=0L) {val dt=((time-last)/1e9).coerceIn(0.0,.1);for(s in springs){s.stiffness=config.stiffness;s.damping=config.damping;s.mass=config.mass;s.step(dt)}}
  last=time;view.invalidate()
  if(springs.any { !it.resting() })wake() else last=0
 }
 override fun onViewAttachedToWindow(v:View) {}
 override fun onViewDetachedFromWindow(v:View) {Choreographer.getInstance().removeFrameCallback(this);scheduled=false;last=0;tracker?.recycle();tracker=null}
}
