package br.com.atlasfit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/** Original offline illustrations; no downloaded photos or private data. */
internal class FuelArt(context:Context,private val phase:Int):View(context) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private fun color(hex:Long)=hex.toInt()
    private fun oval(c:Canvas,x:Float,y:Float,w:Float,h:Float,col:Long){p.color=color(col);c.drawOval(x,y,x+w,y+h,p)}
    private fun round(c:Canvas,x:Float,y:Float,w:Float,h:Float,r:Float,col:Long){p.color=color(col);c.drawRoundRect(x,y,x+w,y+h,r,r,p)}
    private fun line(c:Canvas,x:Float,y:Float,X:Float,Y:Float,col:Long,width:Float){p.color=color(col);p.strokeWidth=width;p.strokeCap=Paint.Cap.ROUND;c.drawLine(x,y,X,Y,p)}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val s=minOf(width/320f,height/164f)
        c.save();c.translate((width-320*s)/2,(height-164*s)/2);c.scale(s,s)
        round(c,0f,0f,320f,164f,18f,0xff101a27)
        if(phase==1){
            round(c,40f,30f,87f,113f,20f,0xff507a91)
            round(c,55f,39f,57f,94f,14f,0xff8ed7e9)
            round(c,62f,17f,43f,20f,5f,0xffb2c6d6)
            round(c,63f,70f,41f,35f,6f,0xffe5f4f7)
            line(c,70f,88f,97f,88f,0xff47798b,4f)
            round(c,179f,36f,89f,107f,15f,0xff233c49)
            round(c,189f,66f,69f,67f,8f,0xff68bfd2)
            for(i in 0..4)line(c,196f,81f+i*10,207f,81f+i*10,0xffd9f7ff,2f)
            oval(c,215f,11f,13f,22f,0xff76cfe5);oval(c,242f,21f,9f,14f,0xff76cfe5)
        }else{
            if(phase==0){
                oval(c,19f,24f,135f,129f,0xffb6c7d0)
                oval(c,27f,32f,119f,113f,0xffe6e1cc)
                for(i in 0..34){
                    val x=39f+((i*31)%82);val y=44f+((i*17)%76)
                    oval(c,x,y,9f,4f,0xffc7a477)
                }
                for(i in 0..6){
                    val a=i*.85;val x=72f+30f*cos(a).toFloat();val y=75f+28f*sin(a).toFloat()
                    oval(c,x,y,22f,20f,0xfff2d67b);oval(c,x+5f,y+5f,11f,10f,0xffffeaaa)
                    oval(c,x+10f,y+9f,3f,3f,0xff8f6a42)
                }
                plate(c,235f,82f,59f,false)
            }else{
                plate(c,116f,81f,73f,true)
                round(c,211f,44f,76f,93f,17f,0xffa7bdc8)
                oval(c,217f,45f,64f,23f,0xffeee8dc)
                for(i in 0..3)oval(c,225f+i*10,48f+(i%2)*6,14f,12f,0xffe8ca6f)
                round(c,222f,88f,54f,27f,6f,0xffdfe9ee)
                line(c,231f,100f,267f,100f,0xff668a94,3f)
            }
        }
        c.restore()
    }
    private fun plate(c:Canvas,x:Float,y:Float,r:Float,beans:Boolean){
        oval(c,x-r,y-r,r*2,r*2,0xffc3d2d9)
        oval(c,x-r+7,y-r+7,r*2-14,r*2-14,0xffe5e8e1)
        oval(c,x-r*.76f,y-r*.57f,r*.80f,r*.91f,0xfff8f4dd)
        for(i in 0..26){
            val X=x-r*.68f+(i*13%35)*r/59f;val Y=y-r*.50f+(i*11%41)*r/59f
            oval(c,X,Y,5f,2f,0xffcfc8ab)
        }
        c.save();c.rotate(-28f,x+r*.25f,y-r*.18f)
        round(c,x-r*.08f,y-r*.58f,r*.76f,r*.71f,12f,0xffbd7943)
        for(i in 0..3)line(c,x+r*.01f,y-r*.46f+i*r*.15f,x+r*.57f,y-r*.46f+i*r*.15f,0xff754329,3f)
        c.restore()
        for(i in 0..11){
            val X=x-r*.31f+(i*13%56)*r/65;val Y=y+r*.22f+(i*7%23)*r/65
            oval(c,X,Y,12f,10f,if(i%3==0)0xffe7a047 else 0xff5b9860)
        }
        if(beans)for(i in 0..9)oval(c,x-r*.72f+(i%3)*8,y+r*.31f+(i/3)*6,9f,5f,0xff76513e)
    }
}
