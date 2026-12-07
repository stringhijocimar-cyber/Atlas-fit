package br.com.atlasfit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.LinearGradient
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI

/** Deliberately schematic side-view joint animation with fixed-length segments. */
internal class JointMotionView(context:Context,private val id:String):View(context) {
    private data class P(val x:Float,val y:Float) {
        fun offset(length:Float,degrees:Float):P {
            val a=degrees*PI/180
            return P(x+length*cos(a).toFloat(),y+length*sin(a).toFloat())
        }
    }
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var time=0f
    private var last=0L
    var playing=true
        set(value) { field=value;last=0;invalidate() }
    var slow=false
    fun reset(){time=0f;last=0;invalidate()}
    private val skin=0xffaebcc4.toInt()
    private val muscle=0xffb6f670.toInt()
    private val secondary=0xff55b9a8.toInt()
    private val equipment=0xff53636e.toInt()
    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        val now=SystemClock.uptimeMillis()
        if(playing && last!=0L) time+=(now-last).coerceAtMost(100).toFloat()/(if(slow) 7000f else 4200f)
        last=now
        val p=((1-cos(time*2*PI))/2).toFloat()
        canvas.drawColor(0xff0d171d.toInt())
        canvas.save()
        val scale=minOf(width/300f,height/300f)
        canvas.translate((width-300*scale)/2,(height-300*scale)/2);canvas.scale(scale,scale)
        paint.color=0xff26383c.toInt();paint.strokeWidth=1.5f
        canvas.drawLine(22f,266f,278f,266f,paint)
        when(id) {
            "squat"->squat(canvas,p)
            "leg_extension"->extension(canvas,p)
            "front_raise"->standingArm(canvas,p,false)
            "pushdown"->standingArm(canvas,p,true)
            "bench","incline"->press(canvas,p,id=="incline")
        }
        canvas.restore()
        if(playing && isAttachedToWindow)postInvalidateOnAnimation()
    }
    override fun onDetachedFromWindow(){super.onDetachedFromWindow();last=0}
    private fun line(c:Canvas,a:P,b:P,color:Int,w:Float){
        paint.shader=null;paint.color=color;paint.strokeWidth=w;paint.strokeCap=Paint.Cap.ROUND;paint.style=Paint.Style.STROKE;c.drawLine(a.x,a.y,b.x,b.y,paint);paint.style=Paint.Style.FILL
    }
    private fun joint(c:Canvas,p:P,r:Float,color:Int=skin){paint.shader=null;paint.color=color;paint.style=Paint.Style.FILL;c.drawCircle(p.x,p.y,r,paint)}
    private fun limb(c:Canvas,a:P,b:P,w:Float,color:Int=skin){
        line(c,a,b,0xff52616a.toInt(),w+3);line(c,a,b,color,w);joint(c,a,w*.40f,color);joint(c,b,w*.38f,color)
    }
    private fun torso(c:Canvas,hip:P,shoulder:P){
        line(c,hip,shoulder,0xff52616a.toInt(),42f)
        paint.shader=LinearGradient(hip.x-18,hip.y,hip.x+22,hip.y,0xff748893.toInt(),0xffc5d1d7.toInt(),Shader.TileMode.CLAMP)
        paint.style=Paint.Style.STROKE;paint.strokeWidth=36f;paint.strokeCap=Paint.Cap.ROUND;c.drawLine(hip.x,hip.y,shoulder.x,shoulder.y,paint)
        paint.shader=null;paint.style=Paint.Style.FILL
    }
    private fun head(c:Canvas,shoulder:P,angle:Float){
        val neck=shoulder.offset(17f,angle);line(c,shoulder,neck,skin,12f);joint(c,neck.offset(14f,angle),16f)
    }
    private fun bar(c:Canvas,hand:P){line(c,P(hand.x-27,hand.y),P(hand.x+27,hand.y),equipment,5f);joint(c,hand,10f,0xff82929b.toInt())}
    private fun squat(c:Canvas,t:Float){
        val ankle=P(172f,251f)
        val knee=ankle.offset(54f,-90f+25f*t)
        val hip=knee.offset(56f,-90f-76f*t)
        val angle=-90f+36f*t
        val shoulder=hip.offset(68f,angle)
        limb(c,ankle,knee,20f);limb(c,knee,hip,27f,muscle);torso(c,hip,shoulder);head(c,shoulder,angle)
        val elbow=shoulder.offset(35f,45f);val hand=elbow.offset(30f,-108f)
        limb(c,shoulder,elbow,15f);limb(c,elbow,hand,12f);bar(c,shoulder.offset(2f,180f))
        line(c,ankle,ankle.offset(26f,0f),skin,14f)
    }
    private fun extension(c:Canvas,t:Float){
        val hip=P(105f,164f);val shoulder=P(100f,93f);val knee=P(164f,164f);val foot=knee.offset(60f,84f-84f*t)
        line(c,P(70f,182f),P(155f,182f),equipment,12f);line(c,P(80f,103f),P(80f,183f),equipment,10f)
        line(c,P(91f,185f),P(91f,263f),equipment,7f);line(c,P(142f,185f),P(142f,263f),equipment,7f)
        torso(c,hip,shoulder);head(c,shoulder,-90f);limb(c,hip,knee,27f,muscle);limb(c,knee,foot,20f)
        line(c,foot,foot.offset(17f,0f),skin,12f);joint(c,foot,12f,equipment)
        val elbow=shoulder.offset(37f,75f);val hand=elbow.offset(37f,40f);limb(c,shoulder,elbow,14f);limb(c,elbow,hand,12f)
    }
    private fun standingArm(c:Canvas,t:Float,push:Boolean){
        val hip=P(130f,155f);val shoulder=P(130f,86f);val knee=P(130f,207f);val foot=P(130f,254f)
        limb(c,hip,knee,25f);limb(c,knee,foot,19f);line(c,foot,P(153f,254f),skin,12f);torso(c,hip,shoulder);head(c,shoulder,-90f)
        val angle=if(push)80f else 85f-85f*t
        val elbow=shoulder.offset(36f,angle)
        val hand=elbow.offset(35f,if(push)-10f+90f*t else angle-8f)
        limb(c,shoulder,elbow,16f,if(push)muscle else secondary);limb(c,elbow,hand,12f)
        if(!push){joint(c,shoulder,13f,muscle);bar(c,hand)}
        else { line(c,P(237f,25f),P(237f,263f),equipment,8f);line(c,P(237f,25f),hand,equipment,2f);bar(c,hand) }
    }
    private fun press(c:Canvas,t:Float,incline:Boolean){
        val hip=P(181f,178f);val angle=if(incline)-148f else 180f;val shoulder=hip.offset(70f,angle)
        val knee=hip.offset(44f,24f);val foot=knee.offset(57f,88f)
        line(c,shoulder.offset(14f,90f),hip.offset(16f,90f),equipment,13f);line(c,P(180f,200f),P(180f,265f),equipment,7f)
        limb(c,hip,knee,25f);limb(c,knee,foot,18f);line(c,foot,foot.offset(18f,0f),skin,12f)
        torso(c,hip,shoulder);head(c,shoulder,angle)
        val elbow=shoulder.offset(37f,8f-88f*t);val hand=elbow.offset(37f,-90f)
        limb(c,shoulder,elbow,17f,secondary);limb(c,elbow,hand,13f);joint(c,shoulder.offset(14f,20f),14f,muscle);bar(c,hand)
    }
    companion object { fun supports(id:String)=id in setOf("squat","leg_extension","front_raise","pushdown","bench","incline") }
}
