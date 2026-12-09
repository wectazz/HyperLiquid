package com.hyperliquid.module
import android.graphics.*
import kotlin.math.*
/** Separate background layer: icons and text never enter this renderer. */
class LiquidRenderer {
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 private val path=Path()
 private val rect=RectF()
 fun draw(c:Canvas,left:Float,top:Float,right:Float,bottom:Float,dx:Float,dy:Float,alpha:Float,config:Config) {
  if(right<=left || bottom<=top)return
  val h=bottom-top; val radius=h/2
  paint.shader=null;paint.style=Paint.Style.FILL;paint.color=Color.BLACK;paint.alpha=(alpha.coerceIn(0f,1f)*255).toInt()
  rect.set(left+min(0f,dx),top+min(0f,dy),right+max(0f,dx),bottom+max(0f,dy))
  c.drawRoundRect(rect,radius,radius,paint)
  if(config.liquid && abs(dx)>h*.15f) {
   val sign=if(dx>0)1 else -1; val edge=if(sign>0)right else left
   val cx=edge+dx;val cy=(top+bottom)/2+dy;val r=radius*.65f
   val neck=(radius*config.bridge).toFloat().coerceAtMost(r)
   path.rewind();path.moveTo(edge,cy-neck)
   path.cubicTo(edge+dx*.5f,cy-neck, cx-sign*r,cy-r,cx,cy-r)
   path.cubicTo(cx+sign*r*1.35f,cy-r,cx+sign*r*1.35f,cy+r,cx,cy+r)
   path.cubicTo(cx-sign*r,cy+r,edge+dx*.5f,cy+neck,edge,cy+neck);path.close()
   c.drawPath(path,paint)
  }
  if(config.highlights) {
   paint.color=Color.WHITE;paint.alpha=(alpha*38).toInt();paint.style=Paint.Style.STROKE;paint.strokeWidth=1f
   c.drawRoundRect(rect,radius,radius,paint)
  }
 }
}
