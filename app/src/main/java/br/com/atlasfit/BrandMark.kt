package br.com.atlasfit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

internal class BrandMark(context:Context):View(context) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas) {
        super.onDraw(c)
        val scale=minOf(width/100f,height/100f)
        c.save();c.translate((width-100*scale)/2,(height-100*scale)/2);c.scale(scale,scale)
        fun polygon(color:Int,vararg p:Float){
            val path=Path();path.moveTo(p[0],p[1]);for(i in 2 until p.size step 2)path.lineTo(p[i],p[i+1]);path.close()
            paint.color=color;c.drawPath(path,paint)
        }
        polygon(accentColor,40f,20f,83f,20f,70f,37f,46f,37f,40f,45f,68f,45f,52f,80f,12f,80f,25f,63f,45f,63f,51f,54f,23f,54f)
        polygon(0xff769636.toInt(),86f,20f,98f,20f,62f,80f,51f,80f)
        c.restore()
    }
}
